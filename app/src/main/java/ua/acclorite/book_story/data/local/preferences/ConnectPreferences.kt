/*
 * Book's Story — free and open-source Material You eBook reader.
 * Copyright (C) 2024-2026 Acclorite
 * SPDX-License-Identifier: GPL-3.0-only
 */

package ua.acclorite.book_story.data.local.preferences

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ConnectPreferences @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs = context.getSharedPreferences("connect_preferences", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_SERVER_URL = "server_url"
        private const val KEY_AUTH_TOKEN = "auth_token"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_USERNAME = "username"
        private const val KEY_EMAIL = "email"
        private const val KEY_FIRST_NAME = "first_name"
        private const val KEY_LAST_NAME = "last_name"
        private const val KEY_AVATAR_URL = "avatar_url"
        private const val KEY_AUTH_PROVIDER = "auth_provider"
        private const val KEY_IS_LOGGED_IN = "is_logged_in"
        private const val KEY_IS_GUEST_MODE = "is_guest_mode"

        // Production default over HTTPS (debug builds may configure LAN URL in UI)
        const val DEFAULT_SERVER_URL = "https://naiah.io.vn/data-api"

        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEY_ALIAS = "naiah_connect_prefs_aes_gcm_key"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_LENGTH_BITS = 128
        private const val ENC_PREFIX = "v1:"
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existingKey = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existingKey != null) {
            return existingKey
        }
        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private fun encryptSensitive(plainText: String?): String? {
        if (plainText.isNullOrBlank()) return null
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val ivB64 = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        val cipherBytes = cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8))
        val ctB64 = Base64.encodeToString(cipherBytes, Base64.NO_WRAP)
        return "$ENC_PREFIX$ivB64:$ctB64"
    }

    private fun decryptSensitive(storedValue: String?, prefKey: String): String? {
        if (storedValue.isNullOrBlank()) return null
        if (!storedValue.startsWith(ENC_PREFIX)) {
            // Migrate legacy unencrypted value out of SharedPreferences immediately
            prefs.edit().remove(prefKey).apply()
            return null
        }
        return try {
            val parts = storedValue.removePrefix(ENC_PREFIX).split(":", limit = 2)
            if (parts.size != 2) {
                prefs.edit().remove(prefKey).apply()
                return null
            }
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val cipherBytes = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
            String(cipher.doFinal(cipherBytes), StandardCharsets.UTF_8)
        } catch (_: Exception) {
            prefs.edit().remove(prefKey).apply()
            null
        }
    }

    private val _serverUrlFlow = MutableStateFlow(getServerUrl())
    val serverUrlFlow: StateFlow<String> = _serverUrlFlow.asStateFlow()

    private val _isLoggedInFlow = MutableStateFlow(isLoggedIn())
    val isLoggedInFlow: StateFlow<Boolean> = _isLoggedInFlow.asStateFlow()

    fun getServerUrl(): String {
        return prefs.getString(KEY_SERVER_URL, DEFAULT_SERVER_URL) ?: DEFAULT_SERVER_URL
    }

    fun setServerUrl(url: String) {
        val clean = url.trim().trimEnd('/')
        prefs.edit().putString(KEY_SERVER_URL, clean).apply()
        _serverUrlFlow.value = clean
    }

    fun getAuthToken(): String? {
        return decryptSensitive(prefs.getString(KEY_AUTH_TOKEN, null), KEY_AUTH_TOKEN)
    }

    fun getUserId(): Long? {
        val id = prefs.getLong(KEY_USER_ID, -1L)
        return if (id != -1L) id else null
    }

    fun getUsername(): String? {
        return prefs.getString(KEY_USERNAME, null)
    }

    fun getEmail(): String? {
        return decryptSensitive(prefs.getString(KEY_EMAIL, null), KEY_EMAIL)
    }

    fun getFullName(): String {
        val first = prefs.getString(KEY_FIRST_NAME, "") ?: ""
        val last = prefs.getString(KEY_LAST_NAME, "") ?: ""
        val combined = "$first $last".trim()
        return combined.ifEmpty { getUsername() ?: "User" }
    }

    fun isLoggedIn(): Boolean {
        return prefs.getBoolean(KEY_IS_LOGGED_IN, false) && !getAuthToken().isNullOrBlank()
    }

    fun getAvatarUrl(): String? {
        return prefs.getString(KEY_AVATAR_URL, null)
    }

    fun getAuthProvider(): String? {
        return prefs.getString(KEY_AUTH_PROVIDER, "LOCAL")
    }

    fun isGuestMode(): Boolean {
        return prefs.getBoolean(KEY_IS_GUEST_MODE, false)
    }

    fun setGuestMode(isGuest: Boolean) {
        prefs.edit().putBoolean(KEY_IS_GUEST_MODE, isGuest).apply()
    }

    fun saveSession(
        token: String,
        userId: Long?,
        username: String?,
        email: String?,
        firstName: String?,
        lastName: String?,
        avatarUrl: String? = null,
        authProvider: String? = null
    ) {
        prefs.edit()
            .putString(KEY_AUTH_TOKEN, encryptSensitive(token))
            .putLong(KEY_USER_ID, userId ?: -1L)
            .putString(KEY_USERNAME, username)
            .putString(KEY_EMAIL, encryptSensitive(email))
            .putString(KEY_FIRST_NAME, firstName)
            .putString(KEY_LAST_NAME, lastName)
            .putString(KEY_AVATAR_URL, avatarUrl)
            .putString(KEY_AUTH_PROVIDER, authProvider)
            .putBoolean(KEY_IS_LOGGED_IN, true)
            .putBoolean(KEY_IS_GUEST_MODE, false)
            .apply()
        _isLoggedInFlow.value = true
    }

    fun clearSession() {
        prefs.edit()
            .remove(KEY_AUTH_TOKEN)
            .remove(KEY_USER_ID)
            .remove(KEY_USERNAME)
            .remove(KEY_EMAIL)
            .remove(KEY_FIRST_NAME)
            .remove(KEY_LAST_NAME)
            .remove(KEY_AVATAR_URL)
            .remove(KEY_AUTH_PROVIDER)
            .putBoolean(KEY_IS_LOGGED_IN, false)
            .apply()
        _isLoggedInFlow.value = false
    }
}
