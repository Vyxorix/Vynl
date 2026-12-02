/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.core.data.library

import com.vynl.core.model.DuplicateTrackGroup
import com.vynl.core.model.LibraryTrackEntry
import com.vynl.core.model.SourceKind
import kotlin.math.abs

object DuplicateDetector {

    private val parenSuffixRegex = Regex(
        """\s*[\[(](remaster(?:ed)?|live|deluxe|bonus|explicit|acoustic|mono|stereo|edit|version)[^)\]]*[\])]""",
        RegexOption.IGNORE_CASE
    )
    private val featRegex = Regex("""\s+(feat\.?|ft\.?|featuring)\s+.*$""", RegexOption.IGNORE_CASE)
    private val nonAlphaNumRegex = Regex("""[^a-z0-9]""")

    fun findDuplicateGroups(tracks: List<LibraryTrackEntry>): List<DuplicateTrackGroup> {
        if (tracks.size < 2) return emptyList()

        val buckets = tracks.groupBy { entry ->
            val normTitle = normalizeSegment(entry.track.title)
            val normArtist = normalizeSegment(entry.track.artist)
            "$normTitle|$normArtist"
        }

        val groups = mutableListOf<DuplicateTrackGroup>()
        buckets.forEach { (key, candidates) ->
            if (key == "|" || candidates.size < 2) return@forEach
            val sorted = candidates.sortedByDescending(::qualityScore)
            val primary = sorted.first()
            val matchingDuration = sorted.filter { item ->
                val d1 = primary.track.durationSeconds
                val d2 = item.track.durationSeconds
                d1 <= 0 || d2 <= 0 || abs(d1 - d2) <= 4
            }
            if (matchingDuration.size >= 2) {
                groups += DuplicateTrackGroup(
                    normalizedKey = key,
                    recommendedPrimary = matchingDuration.first(),
                    candidates = matchingDuration
                )
            }
        }
        return groups.sortedByDescending { it.candidates.size }
    }

    fun normalizeSegment(input: String): String {
        val strippedParen = parenSuffixRegex.replace(input.lowercase(), "")
        val strippedFeat = featRegex.replace(strippedParen, "")
        return nonAlphaNumRegex.replace(strippedFeat, "")
    }

    fun qualityScore(entry: LibraryTrackEntry): Int {
        val offlineBonus = if (entry.isDownloaded) 40 else 0
        val likedBonus = if (entry.isLiked) 20 else 0
        return sourceQualityScore(entry.track.source) +
            codecQualityScore(entry.track.qualityBadge) +
            offlineBonus +
            likedBonus
    }

    private fun sourceQualityScore(source: SourceKind): Int = when (source) {
        SourceKind.LOCAL -> 600
        SourceKind.SUBSONIC -> 500
        SourceKind.AUDIUS -> 400
        SourceKind.JAMENDO -> 350
        SourceKind.INTERNET_ARCHIVE -> 300
        SourceKind.YOUTUBE -> 150
    }

    private fun codecQualityScore(qualityBadge: String): Int {
        val badge = qualityBadge.uppercase()
        return when {
            badge.contains("FLAC") || badge.contains("WAV") || badge.contains("24-BIT") -> 80
            badge.contains("320") -> 50
            badge.contains("OPUS") || badge.contains("AAC") -> 35
            else -> 10
        }
    }
}
