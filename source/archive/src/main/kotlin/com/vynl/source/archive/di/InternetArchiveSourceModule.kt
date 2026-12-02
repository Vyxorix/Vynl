/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.source.archive.di

import com.vynl.core.source.MusicSource
import com.vynl.source.archive.InternetArchiveMusicSource
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet

@Module
@InstallIn(SingletonComponent::class)
abstract class InternetArchiveSourceModule {
    @Binds
    @IntoSet
    abstract fun bindInternetArchiveSource(impl: InternetArchiveMusicSource): MusicSource
}
