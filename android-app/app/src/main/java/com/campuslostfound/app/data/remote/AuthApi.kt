package com.campuslostfound.app.data.remote

import android.util.Log
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class AuthApi(private val baseUrl: String) {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
    }

    private val client = HttpClient(OkHttp) {
        install(ContentNegotiation) {
            json(json)
        }
        install(HttpTimeout) {
            requestTimeoutMillis = 15000
            connectTimeoutMillis = 10000
            socketTimeoutMillis = 15000
        }
    }

    suspend fun register(request: RegisterRequestDto): Result<AuthResponseDto> {
        return try {
            val response: HttpResponse = client.post("${baseUrl.trimEnd('/')}/auth/register") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }
            val raw = response.bodyAsText()
            if (response.status.isSuccess()) {
                val parsed = json.decodeFromString(ApiEnvelope.serializer(AuthResponseDto.serializer()), raw)
                val data = parsed.data
                if (parsed.success && data != null && data.token.isNotBlank()) {
                    Result.success(data)
                } else {
                    Result.failure(ApiException(parsed.message.ifBlank { "حدث خطأ غير متوقع. يرجى المحاولة لاحقًا" }))
                }
            } else {
                val message = extractMessage(raw)
                val field = extractField(raw)
                Result.failure(ApiException(message, response.status.value, field))
            }
        } catch (e: Exception) {
            Log.e("AuthApi", "register failed: ${e::class.java.name}: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun login(request: LoginRequestDto): Result<AuthResponseDto> {
        return try {
            val response: HttpResponse = client.post("${baseUrl.trimEnd('/')}/auth/login") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }
            val raw = response.bodyAsText()
            if (response.status.isSuccess()) {
                val parsed = json.decodeFromString(ApiEnvelope.serializer(AuthResponseDto.serializer()), raw)
                val data = parsed.data
                if (parsed.success && data != null && data.token.isNotBlank()) {
                    Result.success(data)
                } else {
                    Result.failure(ApiException(parsed.message.ifBlank { "حدث خطأ غير متوقع. يرجى المحاولة لاحقًا" }))
                }
            } else {
                Result.failure(ApiException(extractMessage(raw), response.status.value, extractField(raw)))
            }
        } catch (e: Exception) {
            Log.e("AuthApi", "login failed: ${e::class.java.name}: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun forgotPassword(request: ForgotPasswordRequestDto): Result<String> {
        return try {
            val response: HttpResponse = client.post("${baseUrl.trimEnd('/')}/auth/forgot-password") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }
            val raw = response.bodyAsText()
            val message = extractMessage(raw)
            if (response.status.isSuccess()) {
                val parsed = json.decodeFromString(ApiEnvelope.serializer(kotlinx.serialization.serializer<Unit?>()), raw)
                if (parsed.success) Result.success(parsed.message.ifBlank { message })
                else Result.failure(ApiException(parsed.message.ifBlank { message }))
            } else {
                Result.failure(ApiException(message, response.status.value, extractField(raw)))
            }
        } catch (e: Exception) {
            Log.e("AuthApi", "forgotPassword failed: ${e::class.java.name}: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun resetPassword(request: ResetPasswordRequestDto): Result<String> {
        return try {
            val response: HttpResponse = client.post("${baseUrl.trimEnd('/')}/auth/reset-password") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }
            val raw = response.bodyAsText()
            val message = extractMessage(raw)
            if (response.status.isSuccess()) {
                val parsed = json.decodeFromString(ApiEnvelope.serializer(kotlinx.serialization.serializer<Unit?>()), raw)
                if (parsed.success) Result.success(parsed.message.ifBlank { message })
                else Result.failure(ApiException(parsed.message.ifBlank { message }))
            } else {
                Result.failure(ApiException(message, response.status.value, extractField(raw)))
            }
        } catch (e: Exception) {
            Log.e("AuthApi", "resetPassword failed: ${e::class.java.name}: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun validateSession(token: String): Result<Boolean> {
        return try {
            val response: HttpResponse = client.get("${baseUrl.trimEnd('/')}/auth/session") {
                header("Authorization", "Bearer $token")
            }
            val raw = response.bodyAsText()
            if (response.status.isSuccess()) {
                val parsed = json.decodeFromString(ApiEnvelope.serializer(SessionDataDto.serializer()), raw)
                val authenticated = parsed.success && parsed.data?.authenticated == true
                if (authenticated) Result.success(true)
                else Result.failure(ApiException(parsed.message.ifBlank { defaultErrorMessage() }, response.status.value))
            } else {
                Result.failure(ApiException(extractMessage(raw), response.status.value, extractField(raw)))
            }
        } catch (e: Exception) {
            Log.e("AuthApi", "validateSession failed: ${e::class.java.name}: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun logout(token: String): Result<Unit> {
        return try {
            val response: HttpResponse = client.post("${baseUrl.trimEnd('/')}/auth/logout") {
                header("Authorization", "Bearer $token")
            }
            val raw = response.bodyAsText()
            if (response.status.isSuccess()) {
                val parsed = json.decodeFromString(ApiEnvelope.serializer(kotlinx.serialization.serializer<Unit?>()), raw)
                if (parsed.success) Result.success(Unit)
                else Result.failure(ApiException(parsed.message.ifBlank { defaultErrorMessage() }, response.status.value))
            } else {
                Result.failure(ApiException(extractMessage(raw), response.status.value, extractField(raw)))
            }
        } catch (e: Exception) {
            Log.e("AuthApi", "logout failed: ${e::class.java.name}: ${e.message}", e)
            Result.failure(e)
        }
    }

    private fun defaultErrorMessage(): String = "حدث خطأ غير متوقع. يرجى المحاولة لاحقًا"

    private fun extractMessage(raw: String): String {
        return try {
            val obj = json.parseToJsonElement(raw).jsonObject
            obj["message"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: defaultErrorMessage()
        } catch (_: Exception) {
            defaultErrorMessage()
        }
    }

    private fun extractField(raw: String): String? {
        return try {
            val obj = json.parseToJsonElement(raw).jsonObject
            val data = obj["data"]?.jsonObject ?: return null
            data["field"]?.jsonPrimitive?.content
        } catch (_: Exception) {
            null
        }
    }

    fun close() {
        client.close()
    }
}

class ApiException(
    message: String,
    val code: Int? = null,
    val field: String? = null
) : Exception(message)
