/*
 * Book's Story — free and open-source Material You eBook reader.
 * Copyright (C) 2024-2026 Acclorite
 * SPDX-License-Identifier: GPL-3.0-only
 */

package ua.acclorite.book_story.presentation.login

import android.os.Parcelable
import androidx.compose.runtime.Composable
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.parcelize.Parcelize
import ua.acclorite.book_story.presentation.navigator.Screen
import ua.acclorite.book_story.ui.login.LoginContent
import ua.acclorite.book_story.ui.login.LoginEffects
import ua.acclorite.book_story.ui.navigator.LocalNavigator

@Parcelize
object LoginScreen : Screen, Parcelable {

    @Composable
    override fun Content() {
        val screenModel = hiltViewModel<LoginModel>()
        val state = screenModel.state.collectAsStateWithLifecycle()
        val navigator = LocalNavigator.current

        LoginEffects(
            effects = screenModel.effects,
            navigator = navigator,
            onEvent = screenModel::onEvent
        )

        LoginContent(
            state = state.value,
            onEvent = screenModel::onEvent
        )
    }
}

