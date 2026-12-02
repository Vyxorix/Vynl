/*
 * Vynl YouTube Source Plugin — Separate Standalone Plugin Package
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.plugin.youtube

import java.io.IOException
import java.net.UnknownHostException
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs
import org.schabi.newpipe.extractor.exceptions.AgeRestrictedContentException
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException
import org.schabi.newpipe.extractor.exceptions.ExtractionException
import org.schabi.newpipe.extractor.exceptions.GeographicRestrictionException
import org.schabi.newpipe.extractor.exceptions.PaidContentException
import org.schabi.newpipe.extractor.exceptions.ParsingException
import org.schabi.newpipe.extractor.exceptions.PrivateContentException
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.exceptions.SignInConfirmNotBotException
import org.schabi.newpipe.extractor.exceptions.YoutubeMusicPremiumContentException

class YouTubeExtractorEngine(
    private val backend: YouTubeBackend,
    private val sleepFn: (Long) -> Unit = { ms -> Thread.sleep(ms) }
) {
    private val activeProfileRef = AtomicReference(YouTubeClientProfile.YOUTUBE_MUSIC_WEB_REMIX)

    fun activeProfile(): YouTubeClientProfile = activeProfileRef.get()

    fun ping(): PluginHealthResponsePayload {
        val start = System.currentTimeMillis()
        return try {
            val tracks = executeWithFallbackAndRetries { profile ->
                backend.fetchTrending(limit = 1, profile = profile)
            }
            val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            PluginHealthResponsePayload(
                ok = true,
                latencyMs = latency,
                activeEndpoint = activeProfileRef.get().label,
                message = "YouTube plugin ready (${activeProfileRef.get().label}, ${tracks.size} probe item, ${latency}ms)",
                streamingOnly = true,
                activeClientProfile = activeProfileRef.get().label
            )
        } catch (ex: Exception) {
            val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            val err = classifyException(ex)
            PluginHealthResponsePayload(
                ok = false,
                latencyMs = latency,
                activeEndpoint = activeProfileRef.get().label,
                message = err.message,
                streamingOnly = true,
                activeClientProfile = activeProfileRef.get().label
            )
        }
    }

    fun refreshResolver(): PluginRefreshResponsePayload {
        backend.resetResolverSession()
        val profiles = YouTubeClientProfile.entries
        val currentIdx = profiles.indexOf(activeProfileRef.get())
        val nextProfile = profiles[(currentIdx + 1) % profiles.size]
        activeProfileRef.set(nextProfile)
        backend.initClientProfile(nextProfile)
        return try {
            backend.fetchSuggestions("music", nextProfile)
            PluginRefreshResponsePayload(
                ok = true,
                activeClientProfile = nextProfile.label,
                message = "YouTube resolver refreshed (${nextProfile.label})"
            )
        } catch (ex: Exception) {
            val mapped = classifyException(ex)
            PluginRefreshResponsePayload(
                ok = false,
                activeClientProfile = nextProfile.label,
                message = "Resolver rotated to ${nextProfile.label}, but probe failed: ${mapped.message}"
            )
        }
    }

    fun search(query: String, filter: String, limit: Int): PluginSearchResponsePayload {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return PluginSearchResponsePayload()
        return try {
            executeWithFallbackAndRetries { profile ->
                val result = backend.search(trimmed, filter, limit.coerceIn(1, 30), profile)
                if (result.tracks.isEmpty() &&
                    result.albums.isEmpty() &&
                    result.artists.isEmpty() &&
                    result.playlists.isEmpty() &&
                    profile.preferMusicFilter
                ) {
                    throw EmptyMusicFilterException()
                }
                result
            }
        } catch (ex: Exception) {
            PluginSearchResponsePayload(error = classifyException(ex))
        }
    }

    fun lookupTrack(trackId: String): PluginTrackLookupPayload {
        if (trackId.isBlank()) {
            return PluginTrackLookupPayload(
                error = PluginErrorPayload("NOT_FOUND", "Track ID is blank.")
            )
        }
        return try {
            val bundle = executeWithFallbackAndRetries { profile ->
                backend.resolveTrackAndStreams(trackId, profile)
            }
            PluginTrackLookupPayload(track = bundle.track)
        } catch (ex: Exception) {
            PluginTrackLookupPayload(error = classifyException(ex))
        }
    }

    fun resolveStream(trackId: String, quality: String): PluginStreamResponsePayload {
        if (trackId.isBlank()) {
            return PluginStreamResponsePayload(
                error = PluginErrorPayload("NOT_FOUND", "Track ID is blank.")
            )
        }
        return try {
            val bundle = executeWithFallbackAndRetries { profile ->
                val resolved = backend.resolveTrackAndStreams(trackId, profile)
                if (resolved.audioCandidates.isEmpty()) {
                    throw ContentNotAvailableException("No audio-only streams available for $trackId.")
                }
                resolved
            }
            val chosen = selectAudioCandidate(bundle.audioCandidates, quality)
                ?: return PluginStreamResponsePayload(
                    error = PluginErrorPayload("UNAVAILABLE", "No playable audio stream found.")
                )
            PluginStreamResponsePayload(
                streamUrl = chosen.streamUrl,
                mimeType = chosen.mimeType,
                bitrateKbps = chosen.bitrateKbps,
                headers = mapOf("User-Agent" to activeProfileRef.get().userAgent),
                expiresAtEpochMs = chosen.expiresAtEpochMs
            )
        } catch (ex: Exception) {
            PluginStreamResponsePayload(error = classifyException(ex))
        }
    }

    fun fetchSuggestions(query: String): PluginSuggestionsPayload {
        if (query.trim().length < 2) return PluginSuggestionsPayload()
        return try {
            val list = executeWithFallbackAndRetries { profile ->
                backend.fetchSuggestions(query.trim(), profile)
            }
            PluginSuggestionsPayload(suggestions = list)
        } catch (ex: Exception) {
            PluginSuggestionsPayload(error = classifyException(ex))
        }
    }

    fun fetchTrending(limit: Int): PluginTracksListPayload = try {
        val tracks = executeWithFallbackAndRetries { profile ->
            backend.fetchTrending(limit.coerceIn(1, 25), profile)
        }
        PluginTracksListPayload(tracks = tracks)
    } catch (ex: Exception) {
        PluginTracksListPayload(error = classifyException(ex))
    }

    private fun <T> executeWithFallbackAndRetries(block: (YouTubeClientProfile) -> T): T {
        val profiles = orderedProfilesStartingWith(activeProfileRef.get())
        var lastError: Throwable? = null
        for (profile in profiles) {
            var attempt = 0
            while (attempt < MAX_RETRIES_PER_PROFILE) {
                try {
                    val result = block(profile)
                    activeProfileRef.set(profile)
                    return result
                } catch (ex: Throwable) {
                    lastError = ex
                    if (!isRetryable(ex)) {
                        if (ex is EmptyMusicFilterException || ex is ParsingException || ex is ContentNotAvailableException) {
                            break // try next client profile
                        }
                        throw ex
                    }
                    attempt++
                    if (attempt < MAX_RETRIES_PER_PROFILE) {
                        sleepFn(RETRY_BACKOFF_MS * attempt)
                    }
                }
            }
        }
        throw lastError ?: IllegalStateException("All YouTube client fallbacks failed.")
    }

    private fun orderedProfilesStartingWith(primary: YouTubeClientProfile): List<YouTubeClientProfile> {
        val others = YouTubeClientProfile.entries.filter { it != primary }
        return listOf(primary) + others
    }

    private fun isRetryable(ex: Throwable): Boolean = when (ex) {
        is AgeRestrictedContentException,
        is GeographicRestrictionException,
        is PrivateContentException,
        is PaidContentException,
        is YoutubeMusicPremiumContentException,
        is ReCaptchaException,
        is SignInConfirmNotBotException,
        is EmptyMusicFilterException -> false
        is UnknownHostException -> false
        is IOException -> true
        else -> ex is ExtractionException && ex !is ContentNotAvailableException
    }

    private fun selectAudioCandidate(
        candidates: List<ResolvedAudioCandidate>,
        quality: String
    ): ResolvedAudioCandidate? {
        if (candidates.isEmpty()) return null
        return when (quality.uppercase()) {
            "DATA_SAVER" -> candidates.minByOrNull { it.bitrateKbps }
            "BALANCED" -> candidates.minByOrNull { abs(it.bitrateKbps - 128) }
            else -> candidates.maxByOrNull { candidate ->
                val opusBonus = if (candidate.mimeType.contains("webm", ignoreCase = true) ||
                    candidate.mimeType.contains("opus", ignoreCase = true)
                ) 32 else 0
                candidate.bitrateKbps + opusBonus
            }
        }
    }

    private fun classifyException(ex: Throwable): PluginErrorPayload = when (ex) {
        is AgeRestrictedContentException -> PluginErrorPayload(
            kind = "UNAVAILABLE",
            message = "Age-restricted YouTube content cannot be streamed without an authenticated session."
        )
        is GeographicRestrictionException -> PluginErrorPayload(
            kind = "UNAVAILABLE",
            message = "This track is geo-restricted in your region by YouTube."
        )
        is PrivateContentException -> PluginErrorPayload(
            kind = "NOT_FOUND",
            message = "This YouTube item is private or removed."
        )
        is PaidContentException,
        is YoutubeMusicPremiumContentException -> PluginErrorPayload(
            kind = "UNAVAILABLE",
            message = "YouTube Music Premium / paid content is not supported."
        )
        is ReCaptchaException,
        is SignInConfirmNotBotException -> PluginErrorPayload(
            kind = "RATE_LIMITED",
            message = "YouTube requested bot verification. Try refreshing the resolver in Settings > Sources.",
            retryAfterSeconds = 60L
        )
        is ContentNotAvailableException -> PluginErrorPayload(
            kind = "NOT_FOUND",
            message = ex.message ?: "Track is unavailable on YouTube."
        )
        is UnknownHostException -> PluginErrorPayload(
            kind = "NETWORK_OFFLINE",
            message = "YouTube unreachable: device appears offline."
        )
        is IOException -> PluginErrorPayload(
            kind = "NETWORK",
            message = "Network error communicating with YouTube: ${ex.message ?: "IO failure"}"
        )
        is ParsingException -> PluginErrorPayload(
            kind = "PARSE",
            message = "YouTube page layout changed. Tap Refresh Resolver in Settings > Sources."
        )
        else -> PluginErrorPayload(
            kind = "UNAVAILABLE",
            message = ex.message ?: "YouTube extraction failed."
        )
    }

    companion object {
        private const val MAX_RETRIES_PER_PROFILE = 2
        private const val RETRY_BACKOFF_MS = 120L
    }
}

private class EmptyMusicFilterException : RuntimeException("Empty result for YT Music filter; fallback to standard")
