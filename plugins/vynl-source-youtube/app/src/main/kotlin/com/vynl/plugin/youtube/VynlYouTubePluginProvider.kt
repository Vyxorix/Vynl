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

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import kotlinx.serialization.json.Json

class VynlYouTubePluginProvider : ContentProvider() {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    internal var engineProvider: () -> YouTubeExtractorEngine = { sharedEngine }

    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        val engine = engineProvider()
        val payloadJson = when (method) {
            PluginContract.METHOD_PING -> {
                json.encodeToString(engine.ping())
            }
            PluginContract.METHOD_REFRESH_RESOLVER -> {
                json.encodeToString(engine.refreshResolver())
            }
            PluginContract.METHOD_SEARCH -> {
                val query = extras?.getString(PluginContract.KEY_QUERY).orEmpty()
                val filter = extras?.getString(PluginContract.KEY_FILTER) ?: "ALL"
                val limit = extras?.getInt(PluginContract.KEY_LIMIT, 20) ?: 20
                json.encodeToString(engine.search(query, filter, limit))
            }
            PluginContract.METHOD_LOOKUP_TRACK -> {
                val trackId = extras?.getString(PluginContract.KEY_TRACK_ID).orEmpty()
                json.encodeToString(engine.lookupTrack(trackId))
            }
            PluginContract.METHOD_RESOLVE_STREAM -> {
                val trackId = extras?.getString(PluginContract.KEY_TRACK_ID).orEmpty()
                val quality = extras?.getString(PluginContract.KEY_QUALITY) ?: "HIGH"
                json.encodeToString(engine.resolveStream(trackId, quality))
            }
            PluginContract.METHOD_FETCH_SUGGESTIONS -> {
                val query = extras?.getString(PluginContract.KEY_QUERY).orEmpty()
                json.encodeToString(engine.fetchSuggestions(query))
            }
            PluginContract.METHOD_FETCH_TRENDING -> {
                val limit = extras?.getInt(PluginContract.KEY_LIMIT, 12) ?: 12
                json.encodeToString(engine.fetchTrending(limit))
            }
            else -> {
                json.encodeToString(
                    PluginHealthResponsePayload(
                        ok = false,
                        message = "Unsupported plugin method: $method",
                        streamingOnly = true
                    )
                )
            }
        }
        return Bundle().apply {
            putString(PluginContract.KEY_PAYLOAD_JSON, payloadJson)
        }
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0

    companion object {
        private val sharedEngine: YouTubeExtractorEngine by lazy {
            YouTubeExtractorEngine(RealNewPipeYouTubeBackend())
        }
    }
}
