/*
 * Book's Story — free and open-source Material You eBook reader.
 * Copyright (C) 2024-2026 Acclorite
 * SPDX-License-Identifier: GPL-3.0-only
 */

package ua.acclorite.book_story.ui.login

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Login
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ua.acclorite.book_story.R
import ua.acclorite.book_story.presentation.connect.AuthTab
import ua.acclorite.book_story.presentation.login.LoginEvent
import ua.acclorite.book_story.presentation.login.LoginState
import ua.acclorite.book_story.ui.common.components.common.StyledText
import ua.acclorite.book_story.ui.common.components.dialog.Dialog
import ua.acclorite.book_story.ui.common.helpers.LocalActivity
import ua.acclorite.book_story.ui.navigator.LocalNavigator

@Composable
fun LoginContent(
    state: LoginState,
    onEvent: (LoginEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val activity = LocalActivity.current
    val navigator = LocalNavigator.current
    var loginPasswordVisible by remember { mutableStateOf(false) }
    var registerPasswordVisible by remember { mutableStateOf(false) }

    BackHandler {
        if (state.showServerConfigDialog) {
            onEvent(LoginEvent.OnToggleServerConfig(false))
            return@BackHandler
        }
        if (state.isVerifying) {
            onEvent(LoginEvent.OnBackToRegister)
            return@BackHandler
        }
        if (navigator.items.value.count() > 1) {
            navigator.pop()
        } else {
            activity.finish()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        // Main Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header Icon & Title
                Icon(
                    imageVector = Icons.Outlined.Cloud,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                )

                Spacer(modifier = Modifier.height(8.dp))

                StyledText(
                    text = stringResource(R.string.login_title),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                )

                Spacer(modifier = Modifier.height(4.dp))

                StyledText(
                    text = stringResource(R.string.login_subtitle),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                )

                Spacer(modifier = Modifier.height(20.dp))

                if (state.isVerifying) {
                    // 2FA Email Verification Mode
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Key,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        StyledText(
                            text = stringResource(R.string.login_verify_title),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        StyledText(
                            text = stringResource(R.string.login_verify_desc, state.pendingEmail),
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        OutlinedTextField(
                            value = state.validateCode,
                            onValueChange = { onEvent(LoginEvent.OnValidateCodeChange(it)) },
                            label = { Text(stringResource(R.string.login_verify_input_label)) },
                            placeholder = { Text("EX: A1B2C3D4") },
                            leadingIcon = {
                                Icon(Icons.Outlined.Key, contentDescription = null)
                            },
                            singleLine = true,
                            enabled = !state.isLoading,
                            textStyle = MaterialTheme.typography.titleLarge.copy(
                                textAlign = TextAlign.Center,
                                letterSpacing = 4.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Button(
                            onClick = { onEvent(LoginEvent.OnConfirmValidateCode) },
                            enabled = !state.isLoading && state.validateCode.length == 8,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            if (state.isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                StyledText(
                                    text = stringResource(R.string.login_btn_verify),
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { onEvent(LoginEvent.OnResendValidateCode) },
                                enabled = !state.isLoading && state.resendCooldown == 0
                            ) {
                                Icon(
                                    Icons.Outlined.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    if (state.resendCooldown > 0)
                                        stringResource(R.string.login_resend_cooldown, state.resendCooldown)
                                    else
                                        stringResource(R.string.login_btn_resend)
                                )
                            }

                            IconButton(
                                onClick = { onEvent(LoginEvent.OnBackToRegister) },
                                enabled = !state.isLoading
                            ) {
                                Icon(
                                    Icons.Outlined.ArrowBack,
                                    contentDescription = stringResource(R.string.login_back_to_register)
                                )
                            }
                        }
                    }
                } else {
                    // Normal Login / Register Mode
                    // 1. Social Login Buttons
                    LoginSocialButtons(
                        isLoading = state.isLoading,
                        onEvent = onEvent
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // 2. Tabs: Login vs Register
                    PrimaryTabRow(
                        selectedTabIndex = state.authTab.ordinal,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Tab(
                            selected = state.authTab == AuthTab.LOGIN,
                            onClick = { onEvent(LoginEvent.OnChangeAuthTab(AuthTab.LOGIN)) },
                            text = { Text(stringResource(R.string.connect_login)) },
                            icon = { Icon(Icons.Outlined.Login, contentDescription = null) }
                        )
                        Tab(
                            selected = state.authTab == AuthTab.REGISTER,
                            onClick = { onEvent(LoginEvent.OnChangeAuthTab(AuthTab.REGISTER)) },
                            text = { Text(stringResource(R.string.connect_register)) },
                            icon = { Icon(Icons.Outlined.PersonAdd, contentDescription = null) }
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Form
                    if (state.authTab == AuthTab.LOGIN) {
                        OutlinedTextField(
                            value = state.loginUsernameOrEmail,
                            onValueChange = { onEvent(LoginEvent.OnLoginUsernameChange(it)) },
                            label = { Text(stringResource(R.string.connect_username_or_email)) },
                            leadingIcon = {
                                Icon(Icons.Outlined.Person, contentDescription = null)
                            },
                            singleLine = true,
                            enabled = !state.isLoading,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Next
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = state.loginPassword,
                            onValueChange = { onEvent(LoginEvent.OnLoginPasswordChange(it)) },
                            label = { Text(stringResource(R.string.connect_password)) },
                            leadingIcon = {
                                Icon(Icons.Outlined.Lock, contentDescription = null)
                            },
                            trailingIcon = {
                                IconButton(onClick = { loginPasswordVisible = !loginPasswordVisible }) {
                                    Icon(
                                        imageVector = if (loginPasswordVisible) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                                        contentDescription = null
                                    )
                                }
                            },
                            visualTransformation = if (loginPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            singleLine = true,
                            enabled = !state.isLoading,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    focusManager.clearFocus()
                                    onEvent(LoginEvent.OnLoginSubmit)
                                }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(20.dp))

                        Button(
                            onClick = {
                                focusManager.clearFocus()
                                onEvent(LoginEvent.OnLoginSubmit)
                            },
                            enabled = !state.isLoading && state.loginUsernameOrEmail.isNotBlank() && state.loginPassword.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            if (state.isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                StyledText(
                                    text = stringResource(R.string.connect_login),
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                            }
                        }
                    } else {
                        // Register Fields
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = state.registerFirstName,
                                onValueChange = { onEvent(LoginEvent.OnRegisterFirstNameChange(it)) },
                                label = { Text(stringResource(R.string.connect_first_name)) },
                                singleLine = true,
                                enabled = !state.isLoading,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = state.registerLastName,
                                onValueChange = { onEvent(LoginEvent.OnRegisterLastNameChange(it)) },
                                label = { Text(stringResource(R.string.connect_last_name)) },
                                singleLine = true,
                                enabled = !state.isLoading,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = state.registerUsername,
                            onValueChange = { onEvent(LoginEvent.OnRegisterUsernameChange(it)) },
                            label = { Text(stringResource(R.string.connect_username)) },
                            leadingIcon = {
                                Icon(Icons.Outlined.Person, contentDescription = null)
                            },
                            singleLine = true,
                            enabled = !state.isLoading,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = state.registerEmail,
                            onValueChange = { onEvent(LoginEvent.OnRegisterEmailChange(it)) },
                            label = { Text(stringResource(R.string.connect_email)) },
                            leadingIcon = {
                                Icon(Icons.Outlined.Email, contentDescription = null)
                            },
                            singleLine = true,
                            enabled = !state.isLoading,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = state.registerPassword,
                            onValueChange = { onEvent(LoginEvent.OnRegisterPasswordChange(it)) },
                            label = { Text(stringResource(R.string.connect_password)) },
                            leadingIcon = {
                                Icon(Icons.Outlined.Lock, contentDescription = null)
                            },
                            trailingIcon = {
                                IconButton(onClick = { registerPasswordVisible = !registerPasswordVisible }) {
                                    Icon(
                                        imageVector = if (registerPasswordVisible) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                                        contentDescription = null
                                    )
                                }
                            },
                            visualTransformation = if (registerPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            singleLine = true,
                            enabled = !state.isLoading,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = state.registerConfirmPassword,
                            onValueChange = { onEvent(LoginEvent.OnRegisterConfirmPasswordChange(it)) },
                            label = { Text("Confirm Password") },
                            leadingIcon = {
                                Icon(Icons.Outlined.Lock, contentDescription = null)
                            },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            enabled = !state.isLoading,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(20.dp))

                        Button(
                            onClick = {
                                focusManager.clearFocus()
                                onEvent(LoginEvent.OnRegisterSubmit)
                            },
                            enabled = !state.isLoading && state.registerUsername.isNotBlank() && state.registerEmail.isNotBlank() && state.registerPassword.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            if (state.isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                StyledText(
                                    text = stringResource(R.string.connect_btn_register),
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Prominent Secondary CTA: Skip & Read Offline
        LoginSkipButton(onEvent = onEvent)

        Spacer(modifier = Modifier.height(16.dp))

        // Server Settings Footer Button
        Row(
            modifier = Modifier
                .clickable { onEvent(LoginEvent.OnToggleServerConfig(true)) }
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Dns,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            StyledText(
                text = stringResource(R.string.connect_server_settings),
                style = MaterialTheme.typography.labelMedium.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }

        Spacer(modifier = Modifier.height(24.dp))
    }

    // Server Config Dialog
    if (state.showServerConfigDialog) {
        Dialog(
            icon = Icons.Outlined.Dns,
            title = stringResource(R.string.connect_server_settings),
            description = stringResource(R.string.connect_server_url_hint),
            actionEnabled = state.tempServerUrlInput.isNotBlank(),
            disableOnClick = false,
            onDismiss = { onEvent(LoginEvent.OnToggleServerConfig(false)) },
            onAction = { onEvent(LoginEvent.OnSaveServerUrl) },
            withContent = true,
            items = {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp)
                    ) {
                        OutlinedTextField(
                            value = state.tempServerUrlInput,
                            onValueChange = { onEvent(LoginEvent.OnServerUrlInputChange(it)) },
                            label = { Text(stringResource(R.string.connect_server_url)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        )
    }
}
