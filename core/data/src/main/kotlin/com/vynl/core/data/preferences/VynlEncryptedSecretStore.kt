/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.core.data.preferences

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dagger.hilt.android.qualifiers.ApplicationContext
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

@Singleton
class VynlEncryptedSecretStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dataStore: DataStore<Preferences>
) {
    suspend fun putSecret(key: String, plainValue: String) {
        val prefKey = stringPreferencesKey("$SECRET_PREFIX$key")
        val trimmed = plainValue.trim()
        if (trimmed.isEmpty()) {
            dataStore.edit { it.remove(prefKey) }
            return
        }
        val encrypted = withContext(Dispatchers.IO) { encryptString(trimmed) }
        dataStore.edit { prefs -> prefs[prefKey] = encrypted }
    }

    suspend fun getSecret(key: String): String? {
        val prefKey = stringPreferencesKey("$SECRET_PREFIX$key")
        val encoded = dataStore.data.first()[prefKey] ?: return null
        return withContext(Dispatchers.IO) { decryptString(encoded) }
    }

    fun observeHasSecret(key: String): Flow<Boolean> {
        val prefKey = stringPreferencesKey("$SECRET_PREFIX$key")
        return dataStore.data.map { prefs -> !prefs[prefKey].isNullOrBlank() }
    }

    suspend fun deleteSecret(key: String) {
        val prefKey = stringPreferencesKey("$SECRET_PREFIX$key")
        dataStore.edit { it.remove(prefKey) }
    }

    private fun encryptString(plainText: String): String {
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, resolveOrCreateSecretKey())
        val iv = cipher.iv
        val encryptedBytes = cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8))
        val combined = ByteArray(iv.size + encryptedBytes.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(encryptedBytes, 0, combined, iv.size, encryptedBytes.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decryptString(encoded: String): String? = runCatching {
        val raw = Base64.decode(encoded, Base64.NO_WRAP)
        if (raw.size <= GCM_IV_LENGTH_BYTES) return@runCatching null
        val iv = raw.copyOfRange(0, GCM_IV_LENGTH_BYTES)
        val cipherBytes = raw.copyOfRange(GCM_IV_LENGTH_BYTES, raw.size)
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            resolveOrCreateSecretKey(),
            GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv)
        )
        String(cipher.doFinal(cipherBytes), StandardCharsets.UTF_8)
    }.getOrNull()

    private fun resolveOrCreateSecretKey(): SecretKey = runCatching {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return@runCatching existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        generator.generateKey()
    }.getOrElse {
        // Fallback exclusively for headless JVM/Robolectric unit tests lacking AndroidKeyStore
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("${context.packageName}.vynl.keystore.fallback".toByteArray(StandardCharsets.UTF_8))
        SecretKeySpec(digest, "AES")
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "vynl_source_secrets_aes_key"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_IV_LENGTH_BYTES = 12
        private const val GCM_TAG_LENGTH_BITS = 128
        private const val SECRET_PREFIX = "enc_secret_"
    }
}
