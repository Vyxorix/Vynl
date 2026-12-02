/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.source.audius

import com.vynl.core.model.SourceKind
import com.vynl.core.source.SourceError
import com.vynl.core.source.SourceResult
import java.io.IOException
import java.net.UnknownHostException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

internal class AudiusDiscoveryClient(
    private val httpClient: OkHttpClient,
    private val json: Json,
    private val gatewayUrl: String = DEFAULT_GATEWAY_URL,
    private val fallbackHosts: List<String> = DEFAULT_FALLBACK_HOSTS,
    private val appName: String = DEFAULT_APP_NAME
) {
    private val hostMutex = Mutex()
    private var cachedHost: String? = null

    suspend fun activeHost(): String = hostMutex.withLock {
        cachedHost?.let { return@withLock it }
        val discovered = fetchDiscoveredHost()
        val chosen = discovered ?: fallbackHosts.first()
        cachedHost = chosen
        chosen
    }

    suspend fun invalidateHost(failedHost: String) {
        hostMutex.withLock {
            if (cachedHost == failedHost) {
                val index = fallbackHosts.indexOf(failedHost)
                cachedHost = if (index >= 0 && index + 1 < fallbackHosts.size) {
                    fallbackHosts[index + 1]
                } else {
                    null
                }
            }
        }
    }

    suspend fun <T> getJson(
        path: String,
        queryParams: Map<String, String> = emptyMap(),
        decode: (String) -> T
    ): SourceResult<T> = withContext(Dispatchers.IO) {
        val host = activeHost()
        val firstAttempt = executeJsonGet(host, path, queryParams, decode)
        if (firstAttempt is SourceResult.Failure && firstAttempt.error is SourceError.Network) {
            invalidateHost(host)
            val nextHost = activeHost()
            if (nextHost != host) {
                return@withContext executeJsonGet(nextHost, path, queryParams, decode)
            }
        }
        firstAttempt
    }

    suspend fun resolveStreamUrl(trackId: String): SourceResult<String> = withContext(Dispatchers.IO) {
        val host = activeHost()
        val urlBuilder = "$host/v1/tracks/$trackId/stream".toHttpUrlOrNull()?.newBuilder()
            ?: return@withContext SourceResult.Failure(
                SourceError.Unavailable(SourceKind.AUDIUS, "Invalid Audius stream URL for $trackId.")
            )
        urlBuilder.addQueryParameter("app_name", appName)
        val requestUrl = urlBuilder.build()

        val noRedirectClient = httpClient.newBuilder()
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
        val request = Request.Builder()
            .url(requestUrl)
            .get()
            .header("User-Agent", VYNL_USER_AGENT)
            .build()

        try {
            noRedirectClient.newCall(request).execute().use { response ->
                val location = response.header("Location")
                when {
                    response.code in 300..399 && !location.isNullOrBlank() ->
                        SourceResult.Success(location)
                    response.isSuccessful ->
                        SourceResult.Success(requestUrl.toString())
                    response.code == 429 -> {
                        val retryAfter = response.header("Retry-After")?.toLongOrNull()
                        SourceResult.Failure(
                            SourceError.RateLimited(
                                source = SourceKind.AUDIUS,
                                message = "Audius rate limit reached.",
                                retryAfterSeconds = retryAfter
                            )
                        )
                    }
                    response.code == 404 -> SourceResult.Failure(
                        SourceError.NotFound(SourceKind.AUDIUS, "Track stream not found on Audius.")
                    )
                    else -> SourceResult.Failure(
                        SourceError.Unavailable(
                            source = SourceKind.AUDIUS,
                            message = "Audius stream error (HTTP ${response.code})."
                        )
                    )
                }
            }
        } catch (ex: UnknownHostException) {
            invalidateHost(host)
            SourceResult.Failure(
                SourceError.Network(
                    source = SourceKind.AUDIUS,
                    message = "Unable to reach Audius network: ${ex.message ?: "offline"}",
                    isOffline = true
                )
            )
        } catch (ex: IOException) {
            invalidateHost(host)
            SourceResult.Failure(
                SourceError.Network(
                    source = SourceKind.AUDIUS,
                    message = "Network error resolving Audius stream: ${ex.message ?: "IO error"}",
                    isOffline = false
                )
            )
        }
    }

    private fun fetchDiscoveredHost(): String? {
        val request = Request.Builder()
            .url(gatewayUrl)
            .get()
            .header("User-Agent", VYNL_USER_AGENT)
            .build()
        return runCatching {
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val body = response.body?.string() ?: return@use null
                val parsed = json.decodeFromString<AudiusGatewayHostsResponse>(body)
                parsed.data.firstOrNull { it.startsWith("http") }?.trimEnd('/')
            }
        }.getOrNull()
    }

    private fun <T> executeJsonGet(
        host: String,
        path: String,
        queryParams: Map<String, String>,
        decode: (String) -> T
    ): SourceResult<T> {
        val base = "$host/${path.trimStart('/')}".toHttpUrlOrNull()?.newBuilder()
            ?: return SourceResult.Failure(
                SourceError.Unavailable(SourceKind.AUDIUS, "Malformed Audius URL.")
            )
        queryParams.forEach { (k, v) -> base.addQueryParameter(k, v) }
        base.addQueryParameter("app_name", appName)

        val request = Request.Builder()
            .url(base.build())
            .get()
            .header("Accept", "application/json")
            .header("User-Agent", VYNL_USER_AGENT)
            .build()

        return try {
            httpClient.newCall(request).execute().use { response ->
                when {
                    response.isSuccessful -> {
                        val body = response.body?.string().orEmpty()
                        SourceResult.Success(decode(body))
                    }
                    response.code == 429 -> {
                        val retryAfter = response.header("Retry-After")?.toLongOrNull()
                        SourceResult.Failure(
                            SourceError.RateLimited(
                                source = SourceKind.AUDIUS,
                                message = "Audius rate limit exceeded. Try again shortly.",
                                retryAfterSeconds = retryAfter
                            )
                        )
                    }
                    response.code == 404 -> SourceResult.Failure(
                        SourceError.NotFound(SourceKind.AUDIUS, "No matching record found on Audius.")
                    )
                    else -> SourceResult.Failure(
                        SourceError.Unavailable(
                            source = SourceKind.AUDIUS,
                            message = "Audius discovery node returned HTTP ${response.code}."
                        )
                    )
                }
            }
        } catch (ex: UnknownHostException) {
            SourceResult.Failure(
                SourceError.Network(
                    source = SourceKind.AUDIUS,
                    message = "No network connection to Audius (${ex.message ?: "offline"}).",
                    isOffline = true
                )
            )
        } catch (ex: IOException) {
            SourceResult.Failure(
                SourceError.Network(
                    source = SourceKind.AUDIUS,
                    message = "Audius request failed: ${ex.message ?: "network timeout"}",
                    isOffline = false
                )
            )
        } catch (ex: SerializationException) {
            SourceResult.Failure(
                SourceError.ParseError(
                    source = SourceKind.AUDIUS,
                    message = "Unexpected Audius payload format: ${ex.message ?: "parse error"}"
                )
            )
        }
    }

    companion object {
        const val DEFAULT_GATEWAY_URL = "https://api.audius.co"
        const val DEFAULT_APP_NAME = "Vynl"
        const val VYNL_USER_AGENT = "Vynl/1.0 (https://github.com/Vyxorix)"
        val DEFAULT_FALLBACK_HOSTS = listOf(
            "https://discoveryprovider.audius.co",
            "https://discoveryprovider2.audius.co",
            "https://audius-discovery-1.cultur3stake.com"
        )
    }
}
