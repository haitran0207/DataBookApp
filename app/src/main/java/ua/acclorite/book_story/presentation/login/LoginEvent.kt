/*
 * Book's Story — free and open-source Material You eBook reader.
 * Copyright (C) 2024-2026 Acclorite
 * SPDX-License-Identifier: GPL-3.0-only
 */

package ua.acclorite.book_story.presentation.login

import androidx.compose.runtime.Immutable
import ua.acclorite.book_story.presentation.connect.AuthTab

@Immutable
sealed interface LoginEvent {
    data class OnChangeAuthTab(val tab: AuthTab) : LoginEvent

    data class OnLoginUsernameChange(val value: String) : LoginEvent
    data class OnLoginPasswordChange(val value: String) : LoginEvent

    data class OnRegisterUsernameChange(val value: String) : LoginEvent
    data class OnRegisterEmailChange(val value: String) : LoginEvent
    data class OnRegisterPasswordChange(val value: String) : LoginEvent
    data class OnRegisterConfirmPasswordChange(val value: String) : LoginEvent
    data class OnRegisterFirstNameChange(val value: String) : LoginEvent
    data class OnRegisterLastNameChange(val value: String) : LoginEvent

    data object OnLoginSubmit : LoginEvent
    data object OnRegisterSubmit : LoginEvent

    data class OnValidateCodeChange(val value: String) : LoginEvent
    data object OnConfirmValidateCode : LoginEvent
    data object OnResendValidateCode : LoginEvent
    data object OnBackToRegister : LoginEvent

    data class OnStartSocialLogin(val provider: String) : LoginEvent
    data class OnSocialLogin(val provider: String, val tokenOrCode: String) : LoginEvent
    data object OnSkipLogin : LoginEvent

    data class OnToggleServerConfig(val show: Boolean) : LoginEvent
    data class OnServerUrlInputChange(val value: String) : LoginEvent
    data object OnSaveServerUrl : LoginEvent
}

