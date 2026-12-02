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
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import com.vynl.core.model.ArtworkKey
import com.vynl.core.model.SourceKind
import com.vynl.core.model.TrackItem
import com.vynl.core.source.MusicSourceRegistry
import com.vynl.core.source.SourceResult
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient

@OptIn(UnstableApi::class)
internal class VynlResolvingDataSourceFactory(
    context: Context,
    okHttpClient: OkHttpClient,
    private val sourceRegistry: MusicSourceRegistry
) : DataSource.Factory {

    private val upstreamFactory: DataSource.Factory = DefaultDataSource.Factory(
        context,
        OkHttpDataSource.Factory(okHttpClient)
            .setUserAgent("Vynl/1.0 (https://github.com/Vyxorix)")
    )

    private val resolvingFactory = ResolvingDataSource.Factory(upstreamFactory) { dataSpec ->
        resolveDataSpec(dataSpec)
    }

    override fun createDataSource(): DataSource = resolvingFactory.createDataSource()

    private fun resolveDataSpec(dataSpec: DataSpec): DataSpec {
        val uri = dataSpec.uri
        if (uri.scheme != VynlMediaItemMapper.RESOLVE_SCHEME || uri.host != VynlMediaItemMapper.RESOLVE_HOST) {
            return dataSpec
        }
        val placeholderTrack = parsePlaceholderTrack(uri)
        val resolution = runBlocking(Dispatchers.IO) {
            sourceRegistry.resolveStream(placeholderTrack)
        }
        return when (resolution) {
            is SourceResult.Success -> {
                val baseBuilder = dataSpec.buildUpon()
                    .setUri(Uri.parse(resolution.data.streamUrl))
                if (resolution.data.headers.isNotEmpty()) {
                    baseBuilder.setHttpRequestHeaders(resolution.data.headers)
                }
                baseBuilder.build()
            }
            is SourceResult.Failure -> throw IOException(resolution.error.message)
        }
    }

    private fun parsePlaceholderTrack(uri: Uri): TrackItem {
        val segments = uri.pathSegments
        val sourceKind = segments.getOrNull(0)?.let { raw ->
            SourceKind.entries.firstOrNull { it.name == raw }
        }
        val sourceTrackId = segments.getOrNull(1)?.let(Uri::decode)
        if (sourceKind == null || sourceTrackId.isNullOrBlank()) {
            throw IOException("Malformed Vynl stream URI: $uri")
        }
        return TrackItem(
            id = sourceTrackId,
            title = sourceTrackId,
            artist = "",
            album = "",
            durationSeconds = 0,
            source = sourceKind,
            qualityBadge = sourceKind.badgeLabel,
            artwork = ArtworkKey.AMBER_SLEEVE,
            sourceTrackId = sourceTrackId
        )
    }
}
