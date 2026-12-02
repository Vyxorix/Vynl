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

import com.vynl.core.model.TrackItem

data class QueueMutationResult(val queue: List<TrackItem>, val currentIndex: Int)

object QueueReducer {

    fun playNext(queue: List<TrackItem>, currentIndex: Int, track: TrackItem): QueueMutationResult {
        if (queue.isEmpty()) {
            return QueueMutationResult(queue = listOf(track), currentIndex = 0)
        }
        val safeCurrent = currentIndex.coerceIn(0, queue.lastIndex)
        val currentTrackId = queue[safeCurrent].id
        if (currentTrackId == track.id) {
            return QueueMutationResult(queue = queue, currentIndex = safeCurrent)
        }
        val mutable = queue.toMutableList()
        val existingIdx = mutable.indexOfFirst { it.id == track.id }
        var adjustedCurrent = safeCurrent
        if (existingIdx >= 0) {
            mutable.removeAt(existingIdx)
            if (existingIdx < adjustedCurrent) {
                adjustedCurrent -= 1
            }
        }
        val insertIndex = (adjustedCurrent + 1).coerceIn(0, mutable.size)
        mutable.add(insertIndex, track)
        return QueueMutationResult(queue = mutable, currentIndex = adjustedCurrent)
    }

    fun addToQueue(queue: List<TrackItem>, currentIndex: Int, track: TrackItem): QueueMutationResult {
        if (queue.isEmpty()) {
            return QueueMutationResult(queue = listOf(track), currentIndex = 0)
        }
        val safeCurrent = currentIndex.coerceIn(0, queue.lastIndex)
        if (queue.any { it.id == track.id }) {
            return QueueMutationResult(queue = queue, currentIndex = safeCurrent)
        }
        return QueueMutationResult(queue = queue + track, currentIndex = safeCurrent)
    }

    fun moveItem(queue: List<TrackItem>, currentIndex: Int, fromIndex: Int, toIndex: Int): QueueMutationResult {
        val clampedCurrent = currentIndex.coerceIn(0, (queue.size - 1).coerceAtLeast(0))
        if (queue.isEmpty() || fromIndex == toIndex) {
            return QueueMutationResult(queue = queue, currentIndex = clampedCurrent)
        }
        if (fromIndex !in queue.indices || toIndex !in queue.indices) {
            return QueueMutationResult(queue = queue, currentIndex = clampedCurrent)
        }
        val mutable = queue.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        val newCurrent = when {
            currentIndex == fromIndex -> toIndex
            fromIndex < currentIndex && toIndex >= currentIndex -> currentIndex - 1
            fromIndex > currentIndex && toIndex <= currentIndex -> currentIndex + 1
            else -> currentIndex
        }
        return QueueMutationResult(queue = mutable, currentIndex = newCurrent.coerceIn(0, mutable.lastIndex))
    }

    fun removeItem(queue: List<TrackItem>, currentIndex: Int, removeIndex: Int): QueueMutationResult {
        if (queue.isEmpty() || removeIndex !in queue.indices) {
            return QueueMutationResult(queue = queue, currentIndex = currentIndex.coerceAtLeast(0))
        }
        val mutable = queue.toMutableList()
        mutable.removeAt(removeIndex)
        if (mutable.isEmpty()) {
            return QueueMutationResult(queue = emptyList(), currentIndex = 0)
        }
        val newCurrent = when {
            removeIndex < currentIndex -> currentIndex - 1
            removeIndex == currentIndex -> currentIndex.coerceAtMost(mutable.lastIndex)
            else -> currentIndex
        }
        return QueueMutationResult(queue = mutable, currentIndex = newCurrent.coerceIn(0, mutable.lastIndex))
    }
}
