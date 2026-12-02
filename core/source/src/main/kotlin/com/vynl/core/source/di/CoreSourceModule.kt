/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.core.source.di

import android.content.Context
import com.vynl.core.model.SourceKind
import com.vynl.core.source.InstalledPluginMusicSource
import com.vynl.core.source.MusicSource
import com.vynl.core.source.PluginDiscoveryManager
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Singleton
import kotlinx.serialization.json.Json

@Module
@InstallIn(SingletonComponent::class)
object CoreSourceModule {

    @Provides
    @IntoSet
    @Singleton
    fun provideYouTubePluginProxySource(
        @ApplicationContext context: Context,
        discoveryManager: PluginDiscoveryManager,
        json: Json
    ): MusicSource = InstalledPluginMusicSource(
        contentResolver = context.contentResolver,
        pluginInfoProvider = { discoveryManager.findPluginFor(SourceKind.YOUTUBE) },
        kind = SourceKind.YOUTUBE,
        json = json
    )
}
