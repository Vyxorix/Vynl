/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.core.player

import android.media.AudioManager
import com.vynl.core.model.ArtworkKey
import com.vynl.core.model.AudioFocusMode
import com.vynl.core.model.SourceKind
import com.vynl.core.model.TrackItem
import org.junit.Assert.assertEquals
import org.junit.Test

class QueueAndAudioFocusTest {

    private fun track(id: String): TrackItem = TrackItem(
        id = id,
        title = "Track $id",
        artist = "Artist $id",
        album = "Album",
        durationSeconds = 180,
        source = SourceKind.AUDIUS,
        qualityBadge = "320 kbps",
        artwork = ArtworkKey.AMBER_SLEEVE
    )

    @Test
    fun playNextInsertsRightAfterCurrentTrack() {
        val initial = listOf(track("1"), track("2"), track("3"))
        val res = QueueReducer.playNext(initial, currentIndex = 0, track = track("4"))
        assertEquals(listOf("1", "4", "2", "3"), res.queue.map { it.id })
        assertEquals(0, res.currentIndex)
    }

    @Test
    fun addToQueueAppendsWithoutChangingCurrentIndex() {
        val initial = listOf(track("1"), track("2"))
        val res = QueueReducer.addToQueue(initial, currentIndex = 1, track = track("3"))
        assertEquals(listOf("1", "2", "3"), res.queue.map { it.id })
        assertEquals(1, res.currentIndex)
    }

    @Test
    fun moveItemTracksCurrentIndexAcrossMoves() {
        val initial = listOf(track("1"), track("2"), track("3"), track("4"))
        val res = QueueReducer.moveItem(initial, currentIndex = 1, fromIndex = 1, toIndex = 3)
        assertEquals(listOf("1", "3", "4", "2"), res.queue.map { it.id })
        assertEquals(3, res.currentIndex)

        val shifted = QueueReducer.moveItem(initial, currentIndex = 2, fromIndex = 3, toIndex = 0)
        assertEquals(listOf("4", "1", "2", "3"), shifted.queue.map { it.id })
        assertEquals(3, shifted.currentIndex)
    }

    @Test
    fun removeItemAdjustsCurrentIndexCleanly() {
        val initial = listOf(track("1"), track("2"), track("3"))
        val res = QueueReducer.removeItem(initial, currentIndex = 2, removeIndex = 0)
        assertEquals(listOf("2", "3"), res.queue.map { it.id })
        assertEquals(1, res.currentIndex)
    }

    @Test
    fun audioFocusDecisionRespectsDuckVsPauseSetting() {
        assertEquals(
            AudioFocusAction.DUCK,
            evaluateAudioFocusDecision(
                focusChange = AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK,
                mode = AudioFocusMode.DUCK,
                wasPlayingBeforeLoss = false
            )
        )
        assertEquals(
            AudioFocusAction.PAUSE,
            evaluateAudioFocusDecision(
                focusChange = AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK,
                mode = AudioFocusMode.PAUSE,
                wasPlayingBeforeLoss = false
            )
        )
        assertEquals(
            AudioFocusAction.RESUME_FROM_TRANSIENT,
            evaluateAudioFocusDecision(
                focusChange = AudioManager.AUDIOFOCUS_GAIN,
                mode = AudioFocusMode.PAUSE,
                wasPlayingBeforeLoss = true
            )
        )
    }
}
