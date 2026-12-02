/*
 * Book's Story — free and open-source Material You eBook reader.
 * Copyright (C) 2024-2026 Acclorite
 * SPDX-License-Identifier: GPL-3.0-only
 */

package ua.acclorite.book_story.presentation.login

import androidx.compose.runtime.Immutable
import ua.acclorite.book_story.presentation.connect.AuthTab

@Immutable
data class LoginState(
    val authTab: AuthTab = AuthTab.LOGIN,
    val loginUsernameOrEmail: String = "",
    val loginPassword: String = "",
    val registerUsername: String = "",
    val registerEmail: String = "",
    val registerPassword: String = "",
    val registerConfirmPassword: String = "",
    val registerFirstName: String = "",
    val registerLastName: String = "",
    val isVerifying: Boolean = false,
    val validateCode: String = "",
    val pendingUser: String = "",
    val pendingEmail: String = "",
    val resendCooldown: Int = 0,
    val isLoading: Boolean = false,
    val serverUrl: String = "",
    val tempServerUrlInput: String = "",
    val showServerConfigDialog: Boolean = false,
    val isLoggedIn: Boolean = false,
    val isGuestMode: Boolean = false,
    val username: String? = null,
    val email: String? = null,
    val fullName: String? = null,
    val avatarUrl: String? = null,
    val authProvider: String? = null
)

