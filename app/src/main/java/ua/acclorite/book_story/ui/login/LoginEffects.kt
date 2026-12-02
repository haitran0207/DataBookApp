/*
 * Book's Story — free and open-source Material You eBook reader.
 * Copyright (C) 2024-2026 Acclorite
 * SPDX-License-Identifier: GPL-3.0-only
 */

package ua.acclorite.book_story.ui.login

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.collectLatest
import ua.acclorite.book_story.presentation.library.LibraryScreen
import ua.acclorite.book_story.presentation.login.LoginEffect
import ua.acclorite.book_story.presentation.navigator.Navigator

@Composable
fun LoginEffects(
    effects: SharedFlow<LoginEffect>,
    navigator: Navigator
) {
    val context = LocalContext.current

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
                    Toast.makeText(context, "Google Sign-In initialized...", Toast.LENGTH_SHORT).show()
                }

                is LoginEffect.TriggerFacebookSignIn -> {
                    Toast.makeText(context, "Facebook Sign-In initialized...", Toast.LENGTH_SHORT).show()
                }

                is LoginEffect.TriggerGitHubSignIn -> {
                    Toast.makeText(context, "GitHub Sign-In initialized...", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}

