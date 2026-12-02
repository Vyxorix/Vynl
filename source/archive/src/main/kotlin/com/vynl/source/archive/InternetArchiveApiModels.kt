/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.source.archive

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

@Serializable
internal data class ArchiveSearchResponse(val response: ArchiveSearchBody = ArchiveSearchBody())

@Serializable
internal data class ArchiveSearchBody(val numFound: Int = 0, val docs: List<ArchiveDocDto> = emptyList())

@Serializable
internal data class ArchiveDocDto(
    val identifier: String = "",
    val title: JsonElement? = null,
    val creator: JsonElement? = null,
    val year: JsonElement? = null,
    val collection: JsonElement? = null,
    @SerialName("licenseurl") val licenseUrl: JsonElement? = null
)

@Serializable
internal data class ArchiveMetadataResponse(
    val metadata: ArchiveItemMetadataDto = ArchiveItemMetadataDto(),
    val files: List<ArchiveFileDto> = emptyList()
)

@Serializable
internal data class ArchiveItemMetadataDto(
    val identifier: String = "",
    val title: JsonElement? = null,
    val creator: JsonElement? = null,
    val album: JsonElement? = null,
    @SerialName("licenseurl") val licenseUrl: JsonElement? = null
)

@Serializable
internal data class ArchiveFileDto(
    val name: String = "",
    val format: String = "",
    val length: String? = null,
    val bitrate: String? = null,
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null
)

internal fun JsonElement?.firstText(): String? = when (this) {
    is JsonPrimitive -> contentOrNull?.takeIf { it.isNotBlank() }
    is JsonArray -> firstNotNullOfOrNull { it.firstText() }
    else -> null
}
