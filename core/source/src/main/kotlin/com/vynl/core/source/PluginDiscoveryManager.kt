/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.core.source

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ProviderInfo
import android.os.Build
import com.vynl.core.model.InstalledPluginInfo
import com.vynl.core.model.SourceKind
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PluginDiscoveryManager @Inject constructor(@ApplicationContext private val context: Context) {

    fun discoverPlugins(): List<InstalledPluginInfo> {
        val pm = context.packageManager
        val intent = Intent(VynlPluginContract.ACTION_PLUGIN_PROVIDER)
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentContentProviders(
                intent,
                PackageManager.ResolveInfoFlags.of(PackageManager.GET_META_DATA.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentContentProviders(intent, PackageManager.GET_META_DATA)
        }
        return resolveInfos.mapNotNull { info ->
            val provider = info.providerInfo ?: return@mapNotNull null
            buildPluginInfo(pm, provider)
        }
    }

    fun findPluginFor(kind: SourceKind): InstalledPluginInfo? = discoverPlugins().firstOrNull { it.sourceKind == kind }

    private fun buildPluginInfo(pm: PackageManager, provider: ProviderInfo): InstalledPluginInfo? {
        val authority = provider.authority?.takeIf { it.isNotBlank() } ?: return null
        val meta = provider.metaData
        val kindRaw = meta?.getString(VynlPluginContract.META_SOURCE_KIND)
            ?: if (provider.packageName == VynlPluginContract.YOUTUBE_PLUGIN_PACKAGE) {
                SourceKind.YOUTUBE.name
            } else {
                return null
            }
        val kind = SourceKind.entries.firstOrNull { it.name.equals(kindRaw, ignoreCase = true) } ?: return null
        val displayName = meta?.getString(VynlPluginContract.META_DISPLAY_NAME) ?: kind.displayName
        val streamingOnly = meta?.getBoolean(VynlPluginContract.META_STREAMING_ONLY, true) ?: true
        val versionName = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(provider.packageName, PackageManager.PackageInfoFlags.of(0L)).versionName
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(provider.packageName, 0).versionName
            }
        }.getOrNull().orEmpty().ifBlank { "1.0.0" }

        return InstalledPluginInfo(
            packageName = provider.packageName,
            authority = authority,
            sourceKind = kind,
            displayName = displayName,
            versionName = versionName,
            streamingOnly = streamingOnly
        )
    }
}
