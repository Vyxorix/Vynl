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

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import com.vynl.core.model.AudioFocusMode

internal enum class AudioFocusAction {
    NONE,
    DUCK,
    PAUSE,
    RESUME_FROM_TRANSIENT,
    STOP_AND_ABANDON
}

internal fun evaluateAudioFocusDecision(
    focusChange: Int,
    mode: AudioFocusMode,
    wasPlayingBeforeLoss: Boolean
): AudioFocusAction = when (focusChange) {
    AudioManager.AUDIOFOCUS_GAIN ->
        if (wasPlayingBeforeLoss) AudioFocusAction.RESUME_FROM_TRANSIENT else AudioFocusAction.NONE
    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK ->
        if (mode == AudioFocusMode.DUCK) AudioFocusAction.DUCK else AudioFocusAction.PAUSE
    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT ->
        AudioFocusAction.PAUSE
    AudioManager.AUDIOFOCUS_LOSS ->
        AudioFocusAction.STOP_AND_ABANDON
    else -> AudioFocusAction.NONE
}

internal class VynlAudioFocusManager(
    context: Context,
    private val onSetVolume: (Float) -> Unit,
    private val onPause: () -> Unit,
    private val onResume: () -> Unit,
    private val isCurrentlyPlaying: () -> Boolean
) : AudioManager.OnAudioFocusChangeListener {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var focusMode: AudioFocusMode = AudioFocusMode.PAUSE
    private var pausedByTransientLoss: Boolean = false
    private var hasAudioFocus: Boolean = false
    private var focusRequest: AudioFocusRequest? = null

    fun setAudioFocusMode(mode: AudioFocusMode) {
        focusMode = mode
        if (mode == AudioFocusMode.DUCK && !hasAudioFocus) {
            onSetVolume(1.0f)
        }
    }

    fun requestFocus(): Boolean {
        if (hasAudioFocus) return true
        val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(attrs)
                .setAcceptsDelayedFocusGain(true)
                .setWillPauseWhenDucked(focusMode == AudioFocusMode.PAUSE)
                .setOnAudioFocusChangeListener(this)
                .build()
            focusRequest = req
            audioManager.requestAudioFocus(req)
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                this,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN
            )
        }
        hasAudioFocus = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        return hasAudioFocus
    }

    fun abandonFocus() {
        pausedByTransientLoss = false
        onSetVolume(1.0f)
        if (!hasAudioFocus) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(this)
        }
        hasAudioFocus = false
    }

    override fun onAudioFocusChange(focusChange: Int) {
        val action = evaluateAudioFocusDecision(
            focusChange = focusChange,
            mode = focusMode,
            wasPlayingBeforeLoss = pausedByTransientLoss
        )
        when (action) {
            AudioFocusAction.NONE -> {
                onSetVolume(1.0f)
            }
            AudioFocusAction.DUCK -> {
                onSetVolume(DUCK_VOLUME)
            }
            AudioFocusAction.PAUSE -> {
                if (isCurrentlyPlaying()) {
                    pausedByTransientLoss = true
                    onPause()
                }
            }
            AudioFocusAction.RESUME_FROM_TRANSIENT -> {
                pausedByTransientLoss = false
                onSetVolume(1.0f)
                onResume()
            }
            AudioFocusAction.STOP_AND_ABANDON -> {
                pausedByTransientLoss = false
                onSetVolume(1.0f)
                onPause()
                abandonFocus()
            }
        }
    }

    companion object {
        private const val DUCK_VOLUME = 0.25f
    }
}
