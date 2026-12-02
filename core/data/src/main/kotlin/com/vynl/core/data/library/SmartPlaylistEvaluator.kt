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

import com.vynl.core.model.AutoPlaylistKind
import com.vynl.core.model.LibrarySort
import com.vynl.core.model.LibraryTrackEntry
import com.vynl.core.model.ListeningHistoryEntry
import com.vynl.core.model.SmartPlaylistRule
import com.vynl.core.model.SmartPlaylistRuleSet
import com.vynl.core.model.SmartRuleField
import com.vynl.core.model.SmartRuleOperator
import com.vynl.core.model.TrackItem

object SmartPlaylistEvaluator {

    fun evaluate(ruleSet: SmartPlaylistRuleSet, tracks: List<LibraryTrackEntry>): List<LibraryTrackEntry> {
        val filtered = if (ruleSet.rules.isEmpty()) {
            tracks
        } else {
            tracks.filter { entry ->
                if (ruleSet.matchAll) {
                    ruleSet.rules.all { rule -> matchesRule(entry, rule) }
                } else {
                    ruleSet.rules.any { rule -> matchesRule(entry, rule) }
                }
            }
        }
        val sorted = when (ruleSet.sortBy) {
            LibrarySort.RECENTLY_ADDED -> filtered.sortedByDescending { it.addedAtEpochMs }
            LibrarySort.RECENTLY_PLAYED -> filtered.sortedByDescending { it.lastPlayedAtEpochMs ?: 0L }
            LibrarySort.ALPHABETICAL -> filtered.sortedBy { it.track.title.lowercase() }
            LibrarySort.CUSTOM_ORDER -> filtered.sortedBy { it.customOrderIndex }
        }
        val limit = ruleSet.limit?.takeIf { it > 0 }
        return if (limit != null) sorted.take(limit) else sorted
    }

    fun matchesRule(entry: LibraryTrackEntry, rule: SmartPlaylistRule): Boolean {
        val value = rule.value.trim()
        return when (rule.field) {
            SmartRuleField.TITLE -> matchText(entry.track.title, rule.operator, value)
            SmartRuleField.ARTIST -> matchText(entry.track.artist, rule.operator, value)
            SmartRuleField.ALBUM -> matchText(entry.track.album, rule.operator, value)
            SmartRuleField.GENRE -> matchText(entry.track.genre.orEmpty(), rule.operator, value)
            SmartRuleField.SOURCE -> {
                val target = "${entry.track.source.name} ${entry.track.source.displayName}"
                matchText(target, rule.operator, value)
            }
            SmartRuleField.DURATION_SECONDS -> matchNumeric(entry.track.durationSeconds, rule.operator, value)
            SmartRuleField.PLAY_COUNT -> matchNumeric(entry.playCount, rule.operator, value)
            SmartRuleField.LIKED_ONLY -> entry.isLiked
            SmartRuleField.DOWNLOADED_ONLY -> entry.isDownloaded
        }
    }

    fun buildAutoPlaylistTracks(
        kind: AutoPlaylistKind,
        tracks: List<LibraryTrackEntry>,
        history: List<ListeningHistoryEntry>
    ): List<TrackItem> = when (kind) {
        AutoPlaylistKind.RECENTLY_PLAYED -> {
            val fromHistory = history
                .sortedByDescending { it.playedAtEpochMs }
                .distinctBy { it.track.id }
                .map { it.track }
            if (fromHistory.isNotEmpty()) {
                fromHistory.take(50)
            } else {
                tracks
                    .filter { it.lastPlayedAtEpochMs != null }
                    .sortedByDescending { it.lastPlayedAtEpochMs ?: 0L }
                    .map { it.track }
                    .take(50)
            }
        }
        AutoPlaylistKind.ON_REPEAT -> {
            tracks
                .filter { it.playCount > 0 }
                .sortedWith(
                    compareByDescending<LibraryTrackEntry> { it.playCount }
                        .thenByDescending { it.lastPlayedAtEpochMs ?: 0L }
                )
                .map { it.track }
                .take(40)
        }
        AutoPlaylistKind.FORGOTTEN_FAVORITES -> {
            val liked = tracks.filter { it.isLiked }
            val candidates = liked.filter { it.playCount <= 3 || it.lastPlayedAtEpochMs == null }
                .ifEmpty { liked }
            candidates
                .sortedWith(
                    compareBy<LibraryTrackEntry> { it.lastPlayedAtEpochMs ?: 0L }
                        .thenBy { it.playCount }
                )
                .map { it.track }
                .take(40)
        }
    }

    private fun matchText(fieldVal: String, operator: SmartRuleOperator, query: String): Boolean {
        if (query.isEmpty()) return true
        return when (operator) {
            SmartRuleOperator.EQUALS -> fieldVal.equals(query, ignoreCase = true)
            SmartRuleOperator.CONTAINS,
            SmartRuleOperator.GREATER_THAN,
            SmartRuleOperator.LESS_THAN,
            SmartRuleOperator.IS_TRUE -> fieldVal.contains(query, ignoreCase = true)
        }
    }

    private fun matchNumeric(fieldVal: Int, operator: SmartRuleOperator, query: String): Boolean {
        val threshold = query.toIntOrNull() ?: return true
        return when (operator) {
            SmartRuleOperator.GREATER_THAN -> fieldVal >= threshold
            SmartRuleOperator.LESS_THAN -> fieldVal <= threshold
            SmartRuleOperator.EQUALS,
            SmartRuleOperator.CONTAINS -> fieldVal == threshold
            SmartRuleOperator.IS_TRUE -> fieldVal > 0
        }
    }
}
