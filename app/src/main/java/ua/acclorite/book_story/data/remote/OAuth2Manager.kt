/*
 * Book's Story — free and open-source Material You eBook reader.
 * Copyright (C) 2024-2026 Acclorite
 * SPDX-License-Identifier: GPL-3.0-only
 */

package ua.acclorite.book_story.data.remote

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import ua.acclorite.book_story.core.log.logE
import ua.acclorite.book_story.core.log.logI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "OAuth2Manager"
private const val PREFS_NAME = "oauth2_pending_state"
private const val KEY_PROVIDER = "pending_provider"
private const val KEY_STATE = "pending_state"

sealed interface OAuth2CallbackResult {
    data class Success(val provider: String, val tokenOrCode: String) : OAuth2CallbackResult
    data class Error(val provider: String, val message: String) : OAuth2CallbackResult
}

@Singleton
class OAuth2Manager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        const val REDIRECT_URI = "bookstory://oauth2/callback"
        const val PROVIDER_GOOGLE = "GOOGLE"
        const val PROVIDER_FACEBOOK = "FACEBOOK"
        const val PROVIDER_GITHUB = "GITHUB"
    }

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _results = Channel<OAuth2CallbackResult>(Channel.BUFFERED)
    val results = _results.receiveAsFlow()

    fun buildGitHubAuthorizeUrl(clientId: String): String {
        val state = savePendingFlow(PROVIDER_GITHUB)
        return Uri.Builder()
            .scheme("https")
            .authority("github.com")
            .path("login/oauth/authorize")
            .appendQueryParameter("client_id", clientId)
            .appendQueryParameter("redirect_uri", REDIRECT_URI)
            .appendQueryParameter("scope", "read:user user:email")
            .appendQueryParameter("state", state)
            .build()
            .toString()
    }

    fun buildFacebookAuthorizeUrl(appId: String): String {
        val state = savePendingFlow(PROVIDER_FACEBOOK)
        return Uri.Builder()
            .scheme("https")
            .authority("www.facebook.com")
            .path("v20.0/dialog/oauth")
            .appendQueryParameter("client_id", appId)
            .appendQueryParameter("redirect_uri", REDIRECT_URI)
            .appendQueryParameter("response_type", "token")
            .appendQueryParameter("scope", "public_profile,email")
            .appendQueryParameter("state", state)
            .build()
            .toString()
    }

    fun handleRedirectUri(uri: Uri?): Boolean {
        if (uri == null || uri.scheme != "bookstory" || uri.host != "oauth2") {
            return false
        }

        val pendingProvider = prefs.getString(KEY_PROVIDER, null) ?: return false
        val expectedState = prefs.getString(KEY_STATE, null)
        clearPendingFlow()

        val fragmentParams = parseKeyValueString(uri.encodedFragment)
        val returnedState = uri.getQueryParameter("state") ?: fragmentParams["state"]
        if (!expectedState.isNullOrBlank() && returnedState != expectedState) {
            logE(TAG, "OAuth2 state mismatch for $pendingProvider")
            _results.trySend(
                OAuth2CallbackResult.Error(
                    provider = pendingProvider,
                    message = "OAuth state validation failed. Please try again."
                )
            )
            return true
        }

        val error = uri.getQueryParameter("error") ?: fragmentParams["error"]
        if (!error.isNullOrBlank()) {
            val desc = uri.getQueryParameter("error_description")
                ?: fragmentParams["error_description"]
                ?: error
            logE(TAG, "$pendingProvider OAuth error: $desc")
            _results.trySend(OAuth2CallbackResult.Error(pendingProvider, desc))
            return true
        }

        val tokenOrCode = when (pendingProvider) {
            PROVIDER_GITHUB -> uri.getQueryParameter("code") ?: fragmentParams["code"]
            PROVIDER_FACEBOOK -> fragmentParams["access_token"]
                ?: uri.getQueryParameter("access_token")
                ?: uri.getQueryParameter("code")
            else -> uri.getQueryParameter("code") ?: fragmentParams["access_token"]
        }

        if (tokenOrCode.isNullOrBlank()) {
            _results.trySend(
                OAuth2CallbackResult.Error(
                    provider = pendingProvider,
                    message = "No authorization token or code returned from $pendingProvider."
                )
            )
            return true
        }

        logI(TAG, "Received OAuth2 callback for $pendingProvider")
        _results.trySend(OAuth2CallbackResult.Success(pendingProvider, tokenOrCode))
        return true
    }

    private fun savePendingFlow(provider: String): String {
        val state = UUID.randomUUID().toString()
        prefs.edit()
            .putString(KEY_PROVIDER, provider)
            .putString(KEY_STATE, state)
            .apply()
        return state
    }

    private fun clearPendingFlow() {
        prefs.edit().remove(KEY_PROVIDER).remove(KEY_STATE).apply()
    }

    private fun parseKeyValueString(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return raw.split("&")
            .mapNotNull { pair ->
                val idx = pair.indexOf('=')
                if (idx <= 0) return@mapNotNull null
                val key = URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8.name())
                val value = URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8.name())
                key to value
            }
            .toMap()
    }
}
