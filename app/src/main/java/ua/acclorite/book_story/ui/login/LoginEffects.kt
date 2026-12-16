/*
 * Book's Story — free and open-source Material You eBook reader.
 * Copyright (C) 2024-2026 Acclorite
 * SPDX-License-Identifier: GPL-3.0-only
 */

package ua.acclorite.book_story.ui.login

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import ua.acclorite.book_story.R
import ua.acclorite.book_story.core.log.logE
import ua.acclorite.book_story.data.remote.OAuth2Manager
import ua.acclorite.book_story.presentation.library.LibraryScreen
import ua.acclorite.book_story.presentation.login.LoginEffect
import ua.acclorite.book_story.presentation.login.LoginEvent
import ua.acclorite.book_story.presentation.navigator.Navigator
import ua.acclorite.book_story.ui.common.helpers.LocalActivity

private const val TAG = "LoginEffects"

@Composable
fun LoginEffects(
    effects: SharedFlow<LoginEffect>,
    navigator: Navigator,
    onEvent: (LoginEvent) -> Unit
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(effects) {
        effects.collectLatest { effect ->
            when (effect) {
                is LoginEffect.ShowToast -> {
                    Toast.makeText(context, effect.message, Toast.LENGTH_SHORT).show()
                }

                is LoginEffect.NavigateToLibrary -> {
                    navigator.push(
                        LibraryScreen,
                        saveInBackStack = false
                    )
                }

                is LoginEffect.TriggerGoogleSignIn -> {
                    scope.launch {
                        signInWithGoogle(
                            activityContext = activity,
                            webClientId = effect.webClientId,
                            onSuccess = { idToken ->
                                onEvent(LoginEvent.OnSocialLogin(OAuth2Manager.PROVIDER_GOOGLE, idToken))
                            },
                            onError = { message ->
                                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                }

                is LoginEffect.TriggerFacebookSignIn -> {
                    launchCustomTabAuth(context, effect.authUrl, "Facebook")
                }

                is LoginEffect.TriggerGitHubSignIn -> {
                    launchCustomTabAuth(context, effect.authUrl, "GitHub")
                }
            }
        }
    }
}

private suspend fun signInWithGoogle(
    activityContext: Context,
    webClientId: String,
    onSuccess: (String) -> Unit,
    onError: (String) -> Unit
) {
    val credentialManager = CredentialManager.create(activityContext)
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(false)
        .setServerClientId(webClientId)
        .setAutoSelectEnabled(false)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    try {
        val result = credentialManager.getCredential(
            request = request,
            context = activityContext
        )
        val credential = result.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
            onSuccess(googleIdTokenCredential.idToken)
        } else {
            onError("Unexpected credential type: ${credential.type}")
        }
    } catch (_: GetCredentialCancellationException) {
        onError(activityContext.getString(R.string.login_oauth_cancelled, "Google"))
    } catch (_: NoCredentialException) {
        onError(activityContext.getString(R.string.login_google_no_credential))
    } catch (e: GoogleIdTokenParsingException) {
        logE(TAG, "Failed to parse Google ID token: ${e.message}")
        onError("Invalid Google ID token: ${e.message}")
    } catch (e: GetCredentialException) {
        logE(TAG, "Google Credential error: ${e.message}")
        onError("Google Sign-In failed: ${e.message ?: "Unknown error"}")
    } catch (e: Exception) {
        logE(TAG, "Google Sign-In error: ${e.message}")
        onError("Google Sign-In failed: ${e.message ?: "Unknown error"}")
    }
}

private fun launchCustomTabAuth(
    context: Context,
    authUrl: String,
    providerLabel: String
) {
    val uri = Uri.parse(authUrl)
    try {
        CustomTabsIntent.Builder()
            .setShowTitle(true)
            .build()
            .launchUrl(context, uri)
    } catch (_: ActivityNotFoundException) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(
                context,
                context.getString(R.string.login_oauth_no_browser, providerLabel),
                Toast.LENGTH_SHORT
            ).show()
        }
    }
}
