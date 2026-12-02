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

import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException

class NewPipeOkHttpDownloader(
    baseClient: OkHttpClient = defaultClient()
) : Downloader() {

    private val clientRef = AtomicReference(baseClient)
    private val userAgentRef = AtomicReference(DEFAULT_WEB_UA)

    fun setClientProfileUserAgent(userAgent: String) {
        userAgentRef.set(userAgent)
    }

    fun resetSession() {
        val current = clientRef.get()
        current.connectionPool.evictAll()
        clientRef.set(
            current.newBuilder()
                .build()
        )
    }

    override fun execute(request: Request): Response {
        val builder = okhttp3.Request.Builder()
            .url(request.url())

        val bodyBytes = request.dataToSend()
        val requestBody = when {
            bodyBytes != null -> bodyBytes.toRequestBody(null)
            request.httpMethod().equals("POST", ignoreCase = true) -> ByteArray(0).toRequestBody(null)
            else -> null
        }
        builder.method(request.httpMethod(), requestBody)

        var hasUserAgent = false
        for ((headerName, values) in request.headers()) {
            if (headerName.equals("User-Agent", ignoreCase = true)) {
                hasUserAgent = true
            }
            for (value in values) {
                builder.addHeader(headerName, value)
            }
        }
        if (!hasUserAgent) {
            builder.header("User-Agent", userAgentRef.get())
        }

        clientRef.get().newCall(builder.build()).execute().use { response ->
            if (response.code == 429) {
                throw ReCaptchaException(
                    "YouTube rate-limited this client (HTTP 429)",
                    request.url()
                )
            }
            val bodyString = response.body?.string().orEmpty()
            val headerMap = mutableMapOf<String, MutableList<String>>()
            for (name in response.headers.names()) {
                headerMap[name] = response.headers.values(name).toMutableList()
            }
            return Response(
                response.code,
                response.message,
                headerMap,
                bodyString,
                response.request.url.toString()
            )
        }
    }

    companion object {
        const val DEFAULT_WEB_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

        private fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }
}
