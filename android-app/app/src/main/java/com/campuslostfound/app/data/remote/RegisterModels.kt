package com.campuslostfound.app.data.remote

import kotlinx.serialization.Serializable

@Serializable
data class RegisterRequestDto(
    val fullName: String,
    val email: String,
    val phoneNumber: String,
    val password: String
)

@Serializable
data class LoginRequestDto(
    val identifier: String,
    val password: String
)

@Serializable
data class ForgotPasswordRequestDto(
    val email: String
)

@Serializable
data class ResetPasswordRequestDto(
    val token: String,
    val newPassword: String,
    val confirmPassword: String
)

@Serializable
data class UserDto(
    val userId: Long = 0,
    val fullName: String = "",
    val email: String = "",
    val phoneNumber: String = "",
    val createdAt: String = "",
    val role: String = "student"
)

@Serializable
data class AuthResponseDto(
    val token: String = "",
    val expiresAt: String = "",
    val user: UserDto = UserDto()
)

@Serializable
data class SessionDataDto(
    val authenticated: Boolean = false
)

@Serializable
data class ApiEnvelope<T>(
    val success: Boolean = false,
    val message: String = "",
    val data: T? = null
)
