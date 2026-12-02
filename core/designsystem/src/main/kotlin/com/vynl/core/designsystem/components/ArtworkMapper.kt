/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.core.designsystem.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.vynl.core.designsystem.R
import com.vynl.core.model.ArtworkKey

@DrawableRes
fun ArtworkKey.toDrawableRes(): Int = when (this) {
    ArtworkKey.AMBER_SLEEVE -> R.drawable.img_vinyl_cover_amber
    ArtworkKey.CRIMSON_SLEEVE -> R.drawable.img_vinyl_cover_crimson
    ArtworkKey.COBALT_SLEEVE -> R.drawable.img_vinyl_cover_cobalt
    ArtworkKey.AVATAR -> R.drawable.img_profile_avatar
}

@Composable
fun VynlArtworkImage(
    artwork: ArtworkKey,
    artworkUrl: String?,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val fallbackRes = artwork.toDrawableRes()
    if (artworkUrl.isNullOrBlank()) {
        Image(
            painter = painterResource(id = fallbackRes),
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
    } else {
        val context = LocalContext.current
        val fallbackPainter = painterResource(id = fallbackRes)
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(artworkUrl)
                .crossfade(true)
                .allowHardware(false)
                .build(),
            contentDescription = contentDescription,
            placeholder = fallbackPainter,
            error = fallbackPainter,
            fallback = fallbackPainter,
            contentScale = contentScale,
            modifier = modifier
        )
    }
}

fun formatDurationSeconds(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return "%d:%02d".format(mins, secs)
}
