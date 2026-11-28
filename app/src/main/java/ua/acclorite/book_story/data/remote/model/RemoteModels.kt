/*
 * Book's Story — free and open-source Material You eBook reader.
 * Copyright (C) 2024-2026 Acclorite
 * SPDX-License-Identifier: GPL-3.0-only
 */

package ua.acclorite.book_story.data.remote.model

import kotlinx.serialization.Serializable

@Serializable
data class LoginRequest(
    val usernameOrEmail: String,
    val password: String
)

@Serializable
data class RegisterRequest(
    val username: String,
    val email: String,
    val password: String,
    val firstName: String? = null,
    val lastName: String? = null,
    val teamCode: String = "BOOKAPPCUS"
)

@Serializable
data class UserInfoDto(
    val id: Long? = null,
    val userId: Long? = null,
    val username: String? = null,
    val email: String? = null,
    val firstName: String? = null,
    val lastName: String? = null,
    val avatarUrl: String? = null,
    val authProvider: String? = null
)

@Serializable
data class SocialLoginRequest(
    val tokenOrCode: String,
    val provider: String,
    val redirectUri: String? = null
)

@Serializable
data class ConfirmValidateCodeRequest(
    val usernameOrEmail: String,
    val validateCode: String
)

@Serializable
data class ResendValidateCodeRequest(
    val usernameOrEmail: String
)

@Serializable
data class UpdateReadingProgressRequest(
    val bookId: Long? = null,
    val serverBookId: Long? = null,
    val bookTitle: String? = null,
    val currentChapter: Int = 0,
    val totalChapters: Int = 0,
    val progressPercentage: Float = 0f,
    val scrollOffset: Int? = null,
    val scrollIndex: Int? = null,
    val lastReadTimestamp: Long = System.currentTimeMillis()
)

@Serializable
data class AuthenticationDto(
    val token: String? = null,
    val tokenType: String? = null,
    val expiresIn: Long? = null,
    val user: UserInfoDto? = null
)

@Serializable
data class AuthResponseDto<T>(
    val status: String? = null,
    val message: String? = null,
    val data: T? = null,
    val statusCode: Int? = null
)

@Serializable
data class GetAllBooksRequest(
    val userId: Long? = null
)

@Serializable
data class DownloadBookRequest(
    val bookId: Long
)

@Serializable
data class RemoteBookDto(
    val bookId: Long,
    val title: String,
    val author: String? = null,
    val publisher: String? = null,
    val publishedDate: String? = null,
    val language: String? = null,
    val isbn: String? = null,
    val description: String? = null,
    val coverImage: String? = null,
    val totalChapters: Int? = null,
    val fileName: String? = null,
    val filePath: String? = null
)
