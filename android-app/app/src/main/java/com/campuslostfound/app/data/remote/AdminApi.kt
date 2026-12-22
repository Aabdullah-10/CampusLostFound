package com.campuslostfound.app.data.remote

import android.util.Log
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.serializer

class AdminApi(private val baseUrl: String) {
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
            requestTimeoutMillis = 30000
            connectTimeoutMillis = 10000
            socketTimeoutMillis = 30000
        }
    }

    private var closed = false

    suspend fun stats(token: String): Result<AdminStatsDto> {
        return try {
            val response: HttpResponse = client.get("${baseUrl.trimEnd('/')}/admin/stats") {
                header("Authorization", "Bearer $token")
            }
            parseEnvelope(response, AdminStatsDto.serializer())
        } catch (e: Exception) {
            logFailure(e)
            Result.failure(e)
        }
    }

    suspend fun reports(
        status: String?,
        query: String?,
        page: Int,
        limit: Int,
        token: String
    ): Result<AdminReportListDto> {
        return try {
            val response: HttpResponse = client.get("${baseUrl.trimEnd('/')}/admin/reports") {
                header("Authorization", "Bearer $token")
                status?.takeIf { it.isNotBlank() && it != "all" }?.let { parameter("status", it) }
                query?.takeIf { it.isNotBlank() }?.let { parameter("q", it) }
                parameter("page", page)
                parameter("limit", limit)
            }
            parseEnvelope(response, AdminReportListDto.serializer())
        } catch (e: Exception) {
            logFailure(e)
            Result.failure(e)
        }
    }

    suspend fun reportDetail(id: String, token: String): Result<AdminReportDto> {
        return try {
            val response: HttpResponse = client.get("${baseUrl.trimEnd('/')}/admin/reports/$id") {
                header("Authorization", "Bearer $token")
            }
            parseEnvelope(response, AdminReportDto.serializer())
        } catch (e: Exception) {
            logFailure(e)
            Result.failure(e)
        }
    }

    suspend fun approveReport(id: String, token: String): Result<AdminReportDto> {
        return try {
            val response: HttpResponse = client.post("${baseUrl.trimEnd('/')}/admin/reports/$id/approve") {
                header("Authorization", "Bearer $token")
            }
            parseEnvelope(response, AdminReportDto.serializer())
        } catch (e: Exception) {
            logFailure(e)
            Result.failure(e)
        }
    }

    suspend fun rejectReport(id: String, reason: String, token: String): Result<AdminReportDto> {
        return try {
            val response: HttpResponse = client.post("${baseUrl.trimEnd('/')}/admin/reports/$id/reject") {
                contentType(ContentType.Application.Json)
                header("Authorization", "Bearer $token")
                setBody(AdminRejectRequestDto(reason = reason))
            }
            parseEnvelope(response, AdminReportDto.serializer())
        } catch (e: Exception) {
            logFailure(e)
            Result.failure(e)
        }
    }

    suspend fun items(
        status: String?,
        query: String?,
        page: Int,
        limit: Int,
        token: String
    ): Result<AdminItemListDto> {
        return try {
            val response: HttpResponse = client.get("${baseUrl.trimEnd('/')}/admin/items") {
                header("Authorization", "Bearer $token")
                status?.takeIf { it.isNotBlank() && it != "all" }?.let { parameter("status", it) }
                query?.takeIf { it.isNotBlank() }?.let { parameter("q", it) }
                parameter("page", page)
                parameter("limit", limit)
            }
            parseEnvelope(response, AdminItemListDto.serializer())
        } catch (e: Exception) {
            logFailure(e)
            Result.failure(e)
        }
    }

    suspend fun deliverItem(
        key: String,
        claimantName: String,
        claimantId: String,
        note: String?,
        token: String
    ): Result<AdminItemDto> {
        return try {
            val response: HttpResponse = client.post("${baseUrl.trimEnd('/')}/admin/items/$key/deliver") {
                contentType(ContentType.Application.Json)
                header("Authorization", "Bearer $token")
                setBody(AdminDeliveryRequestDto(claimantName, claimantId, note))
            }
            parseEnvelope(response, AdminItemDto.serializer())
        } catch (e: Exception) {
            logFailure(e)
            Result.failure(e)
        }
    }

    suspend fun updateItem(key: String, request: CreateItemRequestDto, token: String): Result<AdminItemDto> {
        return try {
            val response: HttpResponse = client.put("${baseUrl.trimEnd('/')}/admin/items/$key") {
                contentType(ContentType.Application.Json)
                header("Authorization", "Bearer $token")
                setBody(request)
            }
            parseEnvelope(response, AdminItemDto.serializer())
        } catch (e: Exception) {
            logFailure(e)
            Result.failure(e)
        }
    }

    suspend fun deleteItem(key: String, token: String): Result<Unit?> {
        return try {
            val response: HttpResponse = client.delete("${baseUrl.trimEnd('/')}/admin/items/$key") {
                header("Authorization", "Bearer $token")
            }
            parseNullEnvelope(response)
        } catch (e: Exception) {
            logFailure(e)
            Result.failure(e)
        }
    }

    suspend fun lookups(token: String): Result<AdminLookupDto> {
        return try {
            val response: HttpResponse = client.get("${baseUrl.trimEnd('/')}/admin/lookups") {
                header("Authorization", "Bearer $token")
            }
            parseEnvelope(response, AdminLookupDto.serializer())
        } catch (e: Exception) {
            logFailure(e)
            Result.failure(e)
        }
    }

    private suspend fun <T> parseEnvelope(response: HttpResponse, serializer: KSerializer<T>): Result<T> {
        val body = response.bodyAsText()
        return if (response.status.isSuccess()) {
            val parsed = json.decodeFromString(ApiEnvelope.serializer(serializer), body)
            val data = parsed.data
            if (parsed.success && data != null) Result.success(data)
            else Result.failure(ApiException(parsed.message.ifBlank { defaultMessage() }))
        } else {
            Result.failure(ApiException(extractMessage(body), response.status.value, extractField(body)))
        }
    }

    private suspend fun parseNullEnvelope(response: HttpResponse): Result<Unit?> {
        val body = response.bodyAsText()
        return if (response.status.isSuccess()) {
            val parsed = json.decodeFromString(ApiEnvelope.serializer(serializer<Unit?>()), body)
            if (parsed.success) Result.success(null)
            else Result.failure(ApiException(parsed.message.ifBlank { defaultMessage() }))
        } else {
            Result.failure(ApiException(extractMessage(body), response.status.value, extractField(body)))
        }
    }

    private fun defaultMessage(): String = "حدث خطأ غير متوقع. يرجى المحاولة لاحقًا"

    private fun extractMessage(raw: String): String {
        return try {
            val obj = json.parseToJsonElement(raw).jsonObject
            obj["message"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: defaultMessage()
        } catch (_: Exception) {
            defaultMessage()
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

    private fun logFailure(error: Exception) {
        Log.e("AdminApi", "request failed: ${error::class.java.name}: ${error.message}", error)
    }

    fun close() {
        if (closed) return
        closed = true
        client.close()
    }
}
