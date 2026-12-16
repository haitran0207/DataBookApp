/*
 * Book's Story — free and open-source Material You eBook reader.
 * Copyright (C) 2024-2026 Acclorite
 * SPDX-License-Identifier: GPL-3.0-only
 */

package ua.acclorite.book_story.presentation.login

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ua.acclorite.book_story.BuildConfig
import ua.acclorite.book_story.R
import ua.acclorite.book_story.core.log.logE
import ua.acclorite.book_story.core.log.logI
import ua.acclorite.book_story.data.local.preferences.ConnectPreferences
import ua.acclorite.book_story.data.remote.DataEngineerApiClient
import ua.acclorite.book_story.data.remote.OAuth2CallbackResult
import ua.acclorite.book_story.data.remote.OAuth2Manager
import ua.acclorite.book_story.data.remote.model.ConfirmValidateCodeRequest
import ua.acclorite.book_story.data.remote.model.LoginRequest
import ua.acclorite.book_story.data.remote.model.RegisterRequest
import ua.acclorite.book_story.data.remote.model.ResendValidateCodeRequest
import ua.acclorite.book_story.data.remote.model.SocialLoginRequest
import ua.acclorite.book_story.presentation.connect.AuthTab
import javax.inject.Inject

private const val TAG = "LoginModel"

@HiltViewModel
class LoginModel @Inject constructor(
    private val application: Application,
    private val apiClient: DataEngineerApiClient,
    private val connectPreferences: ConnectPreferences,
    private val oAuth2Manager: OAuth2Manager
) : ViewModel() {

    private val mutex = Mutex()

    private val _state = MutableStateFlow(LoginState())
    val state = _state.asStateFlow()

    private val _effects = MutableSharedFlow<LoginEffect>()
    val effects = _effects.asSharedFlow()

    private var cooldownJob: Job? = null

    init {
        val serverUrl = connectPreferences.getServerUrl()
        val isLoggedIn = connectPreferences.isLoggedIn()
        val isGuestMode = connectPreferences.isGuestMode()
        val username = connectPreferences.getUsername()
        val email = connectPreferences.getEmail()
        val fullName = connectPreferences.getFullName()
        val avatarUrl = connectPreferences.getAvatarUrl()
        val authProvider = connectPreferences.getAuthProvider()

        _state.update {
            it.copy(
                serverUrl = serverUrl,
                tempServerUrlInput = serverUrl,
                isLoggedIn = isLoggedIn,
                isGuestMode = isGuestMode,
                username = username,
                email = email,
                fullName = fullName,
                avatarUrl = avatarUrl,
                authProvider = authProvider
            )
        }

        viewModelScope.launch {
            oAuth2Manager.results.collect { result ->
                when (result) {
                    is OAuth2CallbackResult.Success -> {
                        mutex.withLock {
                            socialLogin(result.provider, result.tokenOrCode)
                        }
                    }

                    is OAuth2CallbackResult.Error -> {
                        _effects.emit(
                            LoginEffect.ShowToast("${result.provider} Sign-In failed: ${result.message}")
                        )
                    }
                }
            }
        }
    }

    fun onEvent(event: LoginEvent) {
        viewModelScope.launch {
            mutex.withLock {
                when (event) {
                    is LoginEvent.OnChangeAuthTab -> {
                        _state.update { it.copy(authTab = event.tab) }
                    }

                    is LoginEvent.OnLoginUsernameChange -> {
                        _state.update { it.copy(loginUsernameOrEmail = event.value) }
                    }

                    is LoginEvent.OnLoginPasswordChange -> {
                        _state.update { it.copy(loginPassword = event.value) }
                    }

                    is LoginEvent.OnRegisterUsernameChange -> {
                        _state.update { it.copy(registerUsername = event.value) }
                    }

                    is LoginEvent.OnRegisterEmailChange -> {
                        _state.update { it.copy(registerEmail = event.value) }
                    }

                    is LoginEvent.OnRegisterPasswordChange -> {
                        _state.update { it.copy(registerPassword = event.value) }
                    }

                    is LoginEvent.OnRegisterConfirmPasswordChange -> {
                        _state.update { it.copy(registerConfirmPassword = event.value) }
                    }

                    is LoginEvent.OnRegisterFirstNameChange -> {
                        _state.update { it.copy(registerFirstName = event.value) }
                    }

                    is LoginEvent.OnRegisterLastNameChange -> {
                        _state.update { it.copy(registerLastName = event.value) }
                    }

                    is LoginEvent.OnLoginSubmit -> {
                        loginAccount()
                    }

                    is LoginEvent.OnRegisterSubmit -> {
                        registerAccount()
                    }

                    is LoginEvent.OnValidateCodeChange -> {
                        val cleanCode = event.value.uppercase().take(8)
                        _state.update { it.copy(validateCode = cleanCode) }
                    }

                    is LoginEvent.OnConfirmValidateCode -> {
                        confirmValidationCode()
                    }

                    is LoginEvent.OnResendValidateCode -> {
                        resendValidationCode()
                    }

                    is LoginEvent.OnBackToRegister -> {
                        _state.update {
                            it.copy(
                                isVerifying = false,
                                authTab = AuthTab.REGISTER,
                                validateCode = ""
                            )
                        }
                    }

                    is LoginEvent.OnStartSocialLogin -> {
                        startSocialLogin(event.provider)
                    }

                    is LoginEvent.OnSocialLogin -> {
                        socialLogin(event.provider, event.tokenOrCode)
                    }

                    is LoginEvent.OnSkipLogin -> {
                        skipToGuestMode()
                    }

                    is LoginEvent.OnToggleServerConfig -> {
                        _state.update {
                            it.copy(
                                showServerConfigDialog = event.show,
                                tempServerUrlInput = if (event.show) it.serverUrl else it.tempServerUrlInput
                            )
                        }
                    }

                    is LoginEvent.OnServerUrlInputChange -> {
                        _state.update { it.copy(tempServerUrlInput = event.value) }
                    }

                    is LoginEvent.OnSaveServerUrl -> {
                        val newUrl = _state.value.tempServerUrlInput.trim().trimEnd('/')
                        if (newUrl.isNotBlank()) {
                            connectPreferences.setServerUrl(newUrl)
                            _state.update {
                                it.copy(
                                    serverUrl = newUrl,
                                    showServerConfigDialog = false
                                )
                            }
                            _effects.emit(LoginEffect.ShowToast("Server URL updated: $newUrl"))
                        }
                    }
                }
            }
        }
    }

    private suspend fun loginAccount() {
        val current = _state.value
        val usernameOrEmail = current.loginUsernameOrEmail.trim()
        val password = current.loginPassword

        if (usernameOrEmail.isBlank() || password.isBlank()) {
            _effects.emit(LoginEffect.ShowToast(application.getString(R.string.connect_error_empty_credentials)))
            return
        }

        _state.update { it.copy(isLoading = true) }

        val result = apiClient.login(
            baseUrl = current.serverUrl,
            req = LoginRequest(
                usernameOrEmail = usernameOrEmail,
                password = password
            )
        )

        result.fold(
            onSuccess = { authDto ->
                val token = authDto.token
                if (!token.isNullOrBlank()) {
                    val user = authDto.user
                    val resolvedUserId = user?.id ?: user?.userId
                    connectPreferences.saveSession(
                        token = token,
                        userId = resolvedUserId,
                        username = user?.username ?: usernameOrEmail,
                        email = user?.email,
                        firstName = user?.firstName,
                        lastName = user?.lastName,
                        avatarUrl = user?.avatarUrl,
                        authProvider = user?.authProvider ?: "LOCAL"
                    )

                    _state.update {
                        it.copy(
                            isLoading = false,
                            isLoggedIn = true,
                            isGuestMode = false,
                            username = user?.username ?: usernameOrEmail,
                            email = user?.email,
                            fullName = "${user?.firstName.orEmpty()} ${user?.lastName.orEmpty()}".trim().ifEmpty { usernameOrEmail },
                            avatarUrl = user?.avatarUrl,
                            authProvider = user?.authProvider ?: "LOCAL"
                        )
                    }

                    _effects.emit(LoginEffect.ShowToast(application.getString(R.string.login_success)))
                    _effects.emit(LoginEffect.NavigateToLibrary)
                } else {
                    _state.update { it.copy(isLoading = false) }
                    _effects.emit(LoginEffect.ShowToast("Authentication response missing token"))
                }
            },
            onFailure = { err ->
                logE(TAG, "Login failed: ${err.message}")
                _state.update { it.copy(isLoading = false) }
                _effects.emit(LoginEffect.ShowToast(err.message ?: "Login failed"))
            }
        )
    }

    private suspend fun registerAccount() {
        val current = _state.value
        val username = current.registerUsername.trim()
        val email = current.registerEmail.trim()
        val password = current.registerPassword
        val confirmPassword = current.registerConfirmPassword
        val firstName = current.registerFirstName.trim()
        val lastName = current.registerLastName.trim()

        if (username.isBlank() || email.isBlank() || password.isBlank()) {
            _effects.emit(LoginEffect.ShowToast("Please enter username, email and password."))
            return
        }

        if (password != confirmPassword) {
            _effects.emit(LoginEffect.ShowToast("Passwords do not match."))
            return
        }

        if (password.length < 6) {
            _effects.emit(LoginEffect.ShowToast("Password must be at least 6 characters long."))
            return
        }

        if (!email.contains("@")) {
            _effects.emit(LoginEffect.ShowToast("Please enter a valid email address."))
            return
        }

        _state.update { it.copy(isLoading = true) }

        val result = apiClient.register(
            baseUrl = current.serverUrl,
            req = RegisterRequest(
                username = username,
                email = email,
                password = password,
                firstName = firstName.ifBlank { null },
                lastName = lastName.ifBlank { null },
                teamCode = "CUSTOMER"
            )
        )

        result.fold(
            onSuccess = {
                _state.update {
                    it.copy(
                        isLoading = false,
                        isVerifying = true,
                        pendingUser = username,
                        pendingEmail = email,
                        validateCode = "",
                        resendCooldown = 60
                    )
                }
                startCooldownTimer(60)
                _effects.emit(LoginEffect.ShowToast(application.getString(R.string.login_register_sent_code)))
            },
            onFailure = { err ->
                logE(TAG, "Register failed: ${err.message}")
                _state.update { it.copy(isLoading = false) }
                _effects.emit(LoginEffect.ShowToast("Registration error: ${err.message}"))
            }
        )
    }

    private suspend fun confirmValidationCode() {
        val current = _state.value
        val code = current.validateCode.trim()
        val userOrEmail = current.pendingUser.ifBlank { current.pendingEmail }

        if (code.length < 8) {
            _effects.emit(LoginEffect.ShowToast("Please enter the complete 8-character verification code."))
            return
        }

        _state.update { it.copy(isLoading = true) }

        val result = apiClient.confirmValidateCode(
            baseUrl = current.serverUrl,
            req = ConfirmValidateCodeRequest(
                usernameOrEmail = userOrEmail,
                validateCode = code
            )
        )

        result.fold(
            onSuccess = { msg ->
                _state.update {
                    it.copy(
                        isLoading = false,
                        isVerifying = false,
                        authTab = AuthTab.LOGIN,
                        loginUsernameOrEmail = current.pendingUser,
                        loginPassword = "",
                        validateCode = ""
                    )
                }
                _effects.emit(LoginEffect.ShowToast(msg))
            },
            onFailure = { err ->
                logE(TAG, "Validation failed: ${err.message}")
                _state.update { it.copy(isLoading = false) }
                _effects.emit(LoginEffect.ShowToast("Verification failed: ${err.message}"))
            }
        )
    }

    private suspend fun resendValidationCode() {
        val current = _state.value
        if (current.resendCooldown > 0) return

        val userOrEmail = current.pendingUser.ifBlank { current.pendingEmail }
        if (userOrEmail.isBlank()) return

        _state.update { it.copy(isLoading = true) }

        val result = apiClient.resendValidateCode(
            baseUrl = current.serverUrl,
            req = ResendValidateCodeRequest(usernameOrEmail = userOrEmail)
        )

        result.fold(
            onSuccess = { msg ->
                _state.update {
                    it.copy(
                        isLoading = false,
                        resendCooldown = 60
                    )
                }
                startCooldownTimer(60)
                _effects.emit(LoginEffect.ShowToast(msg))
            },
            onFailure = { err ->
                logE(TAG, "Resend failed: ${err.message}")
                _state.update { it.copy(isLoading = false) }
                _effects.emit(LoginEffect.ShowToast("Failed to resend code: ${err.message}"))
            }
        )
    }

    private suspend fun startSocialLogin(provider: String) {
        when (provider.uppercase()) {
            OAuth2Manager.PROVIDER_GOOGLE -> {
                val clientId = BuildConfig.GOOGLE_WEB_CLIENT_ID.trim()
                if (clientId.isBlank()) {
                    _effects.emit(
                        LoginEffect.ShowToast(
                            application.getString(R.string.login_oauth_not_configured, "Google")
                        )
                    )
                    return
                }
                _effects.emit(LoginEffect.TriggerGoogleSignIn(clientId))
            }

            OAuth2Manager.PROVIDER_FACEBOOK -> {
                val appId = BuildConfig.FACEBOOK_APP_ID.trim()
                if (appId.isBlank()) {
                    _effects.emit(
                        LoginEffect.ShowToast(
                            application.getString(R.string.login_oauth_not_configured, "Facebook")
                        )
                    )
                    return
                }
                val authUrl = oAuth2Manager.buildFacebookAuthorizeUrl(appId)
                _effects.emit(LoginEffect.TriggerFacebookSignIn(authUrl))
            }

            OAuth2Manager.PROVIDER_GITHUB -> {
                val clientId = BuildConfig.GITHUB_CLIENT_ID.trim()
                if (clientId.isBlank()) {
                    _effects.emit(
                        LoginEffect.ShowToast(
                            application.getString(R.string.login_oauth_not_configured, "GitHub")
                        )
                    )
                    return
                }
                val authUrl = oAuth2Manager.buildGitHubAuthorizeUrl(clientId)
                _effects.emit(LoginEffect.TriggerGitHubSignIn(authUrl))
            }

            else -> {
                _effects.emit(LoginEffect.ShowToast("Unsupported social provider: $provider"))
            }
        }
    }

    private suspend fun socialLogin(provider: String, tokenOrCode: String) {
        val current = _state.value
        _state.update { it.copy(isLoading = true) }

        val result = apiClient.socialLogin(
            baseUrl = current.serverUrl,
            req = SocialLoginRequest(
                tokenOrCode = tokenOrCode,
                provider = provider.uppercase(),
                redirectUri = OAuth2Manager.REDIRECT_URI
            )
        )

        result.fold(
            onSuccess = { authDto ->
                val token = authDto.token
                if (!token.isNullOrBlank()) {
                    val user = authDto.user
                    val resolvedUserId = user?.id ?: user?.userId
                    connectPreferences.saveSession(
                        token = token,
                        userId = resolvedUserId,
                        username = user?.username,
                        email = user?.email,
                        firstName = user?.firstName,
                        lastName = user?.lastName,
                        avatarUrl = user?.avatarUrl,
                        authProvider = provider.uppercase()
                    )

                    _state.update {
                        it.copy(
                            isLoading = false,
                            isLoggedIn = true,
                            isGuestMode = false,
                            username = user?.username,
                            email = user?.email,
                            fullName = "${user?.firstName.orEmpty()} ${user?.lastName.orEmpty()}".trim().ifEmpty { user?.username ?: provider },
                            avatarUrl = user?.avatarUrl,
                            authProvider = provider.uppercase()
                        )
                    }

                    _effects.emit(LoginEffect.ShowToast("Signed in with $provider!"))
                    _effects.emit(LoginEffect.NavigateToLibrary)
                } else {
                    _state.update { it.copy(isLoading = false) }
                    _effects.emit(LoginEffect.ShowToast("Social authentication response missing token"))
                }
            },
            onFailure = { err ->
                logE(TAG, "$provider login failed: ${err.message}")
                _state.update { it.copy(isLoading = false) }
                _effects.emit(LoginEffect.ShowToast("$provider login failed: ${err.message}"))
            }
        )
    }

    private suspend fun skipToGuestMode() {
        connectPreferences.setGuestMode(true)
        _state.update { it.copy(isGuestMode = true) }
        _effects.emit(LoginEffect.ShowToast(application.getString(R.string.login_guest_mode_active)))
        _effects.emit(LoginEffect.NavigateToLibrary)
    }

    private fun startCooldownTimer(initialSeconds: Int) {
        cooldownJob?.cancel()
        cooldownJob = viewModelScope.launch {
            for (sec in initialSeconds downTo 0) {
                _state.update { it.copy(resendCooldown = sec) }
                if (sec > 0) delay(1000)
            }
        }
    }
}

