package com.campuslostfound.backend.models

import kotlinx.serialization.Serializable

@Serializable
data class ForgotPasswordRequest(
    val email: String = ""
)

@Serializable
data class ResetPasswordRequest(
    val token: String = "",
    val newPassword: String = "",
    val confirmPassword: String? = null
)
