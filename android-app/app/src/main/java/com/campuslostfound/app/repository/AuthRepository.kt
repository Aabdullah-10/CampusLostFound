package com.campuslostfound.app.repository

import com.campuslostfound.app.data.remote.AuthApi
import com.campuslostfound.app.data.remote.AuthResponseDto
import com.campuslostfound.app.data.remote.ForgotPasswordRequestDto
import com.campuslostfound.app.data.remote.LoginRequestDto
import com.campuslostfound.app.data.remote.RegisterRequestDto
import com.campuslostfound.app.data.remote.ResetPasswordRequestDto

class AuthRepository(private val api: AuthApi) {
    suspend fun register(
        fullName: String,
        email: String,
        phoneNumber: String,
        password: String
    ): Result<AuthResponseDto> {
        return api.register(
            RegisterRequestDto(
                fullName = fullName,
                email = email,
                phoneNumber = phoneNumber,
                password = password
            )
        )
    }

    suspend fun login(identifier: String, password: String): Result<AuthResponseDto> {
        return api.login(LoginRequestDto(identifier = identifier, password = password))
    }

    suspend fun forgotPassword(email: String): Result<String> {
        return api.forgotPassword(ForgotPasswordRequestDto(email = email))
    }

    suspend fun resetPassword(token: String, newPassword: String, confirmPassword: String): Result<String> {
        return api.resetPassword(
            ResetPasswordRequestDto(
                token = token,
                newPassword = newPassword,
                confirmPassword = confirmPassword
            )
        )
    }

    suspend fun validateSession(token: String): Result<Boolean> = api.validateSession(token)

    suspend fun logout(token: String): Result<Unit> = api.logout(token)

    fun close() = api.close()
}
