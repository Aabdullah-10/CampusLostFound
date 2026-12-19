package com.campuslostfound.backend.models

import kotlinx.serialization.Serializable

@Serializable
data class AuthResponse(
    val token: String,
    val expiresAt: String,
    val user: UserDto
)

@Serializable
data class LoginRequest(
    val identifier: String = "",
    val password: String = ""
)
