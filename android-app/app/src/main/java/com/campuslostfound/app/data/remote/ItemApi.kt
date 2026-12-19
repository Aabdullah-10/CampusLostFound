package com.campuslostfound.app.data.remote

import android.util.Log
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class ItemApi(private val baseUrl: String) {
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

    suspend fun feed(
        query: String?,
        type: String?,
        category: String?,
        owner: String?,
        token: String?,
        publicationStatus: String? = null
    ): Result<ItemFeedDto> {
        return try {
            val response: HttpResponse = client.get("${baseUrl.trimEnd('/')}/api/items") {
                query?.takeIf { it.isNotBlank() }?.let { parameter("query", it) }
                type?.takeIf { it.isNotBlank() }?.let { parameter("type", it) }
                category?.takeIf { it.isNotBlank() }?.let { parameter("category", it) }
                owner?.takeIf { it.isNotBlank() }?.let { parameter("owner", it) }
                publicationStatus?.takeIf { it.isNotBlank() }?.let { parameter("publicationStatus", it) }
                token?.takeIf { it.isNotBlank() }?.let { header("Authorization", "Bearer $it") }
            }
            parseEnvelope(response, ItemFeedDto.serializer())
        } catch (e: Exception) {
            Log.e("ItemApi", "request failed: ${e::class.java.name}: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun detail(id: String, token: String?): Result<ItemDto> {
        return try {
            val response: HttpResponse = client.get("${baseUrl.trimEnd('/')}/api/items/$id") {
                token?.takeIf { it.isNotBlank() }?.let { header("Authorization", "Bearer $it") }
            }
            parseEnvelope(response, ItemDto.serializer())
        } catch (e: Exception) {
            Log.e("ItemApi", "request failed: ${e::class.java.name}: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun myDrafts(token: String): Result<ItemFeedDto> {
        return try {
            val response: HttpResponse = client.get("${baseUrl.trimEnd('/')}/api/items/my-drafts") {
                header("Authorization", "Bearer $token")
            }
            parseEnvelope(response, ItemFeedDto.serializer())
        } catch (e: Exception) {
            Log.e("ItemApi", "request failed: ${e::class.java.name}: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun createFound(request: CreateItemRequestDto, token: String): Result<ItemDto> {
        return try {
            val response: HttpResponse = client.post("${baseUrl.trimEnd('/')}/api/items/found") {
                contentType(ContentType.Application.Json)
                header("Authorization", "Bearer $token")
                setBody(request.copy(type = "found"))
            }
            parseEnvelope(response, ItemDto.serializer())
        } catch (e: Exception) {
            Log.e("ItemApi", "request failed: ${e::class.java.name}: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun updateFound(id: String, request: CreateItemRequestDto, token: String): Result<ItemDto> {
        val numericId = id.removePrefix("found-")
        return try {
            val response: HttpResponse = client.put("${baseUrl.trimEnd('/')}/api/items/found/$numericId") {
                contentType(ContentType.Application.Json)
                header("Authorization", "Bearer $token")
                setBody(request.copy(type = "found"))
            }
            parseEnvelope(response, ItemDto.serializer())
        } catch (e: Exception) {
            Log.e("ItemApi", "request failed: ${e::class.java.name}: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun publishFound(id: String, token: String): Result<ItemDto> {
        val numericId = id.removePrefix("found-")
        return try {
            val response: HttpResponse = client.post("${baseUrl.trimEnd('/')}/api/items/found/$numericId/publish") {
                header("Authorization", "Bearer $token")
            }
            parseEnvelope(response, ItemDto.serializer())
        } catch (e: Exception) {
            Log.e("ItemApi", "request failed: ${e::class.java.name}: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun uploadImage(imageBytes: ByteArray, fileName: String, mimeType: String, token: String): Result<String> {
        return try {
            val response: HttpResponse = client.post("${baseUrl.trimEnd('/')}/api/items/images") {
                header("Authorization", "Bearer $token")
                setBody(
                    MultiPartFormDataContent(
                        formData {
                            append(
                                "image",
                                imageBytes,
                                Headers.build {
                                    append(HttpHeaders.ContentType, mimeType)
                                    append(HttpHeaders.ContentDisposition, "filename=\"$fileName\"")
                                }
                            )
                        }
                    )
                )
            }
            val raw = response.bodyAsText()
            if (response.status.isSuccess()) {
                val parsed = json.decodeFromString(ApiEnvelope.serializer(ImageUploadDataDto.serializer()), raw)
                val data = parsed.data
                if (parsed.success && data != null && data.imageUrl.isNotBlank()) {
                    Result.success(data.imageUrl)
                } else {
                    Result.failure(ApiException(parsed.message.ifBlank { "??? ??? ??? ?????. ???? ???????? ??????" }))
                }
            } else {
                Result.failure(ApiException(extractMessage(raw), response.status.value, extractField(raw)))
            }
        } catch (e: Exception) {
            Log.e("ItemApi", "request failed: ${e::class.java.name}: ${e.message}", e)
            Result.failure(e)
        }
    }

    private suspend fun <T> parseEnvelope(response: HttpResponse, serializer: kotlinx.serialization.KSerializer<T>): Result<T> {
        val body = response.bodyAsText()
        return if (response.status.isSuccess()) {
            val parsed = json.decodeFromString(ApiEnvelope.serializer(serializer), body)
            val data = parsed.data
            if (parsed.success && data != null) Result.success(data)
            else Result.failure(ApiException(parsed.message.ifBlank { "??? ??? ??? ?????. ???? ???????? ??????" }))
        } else {
            Result.failure(ApiException(extractMessage(body), response.status.value, extractField(body)))
        }
    }

    private fun extractMessage(raw: String): String {
        return try {
            val obj = json.parseToJsonElement(raw).jsonObject
            obj["message"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                ?: "??? ??? ??? ?????. ???? ???????? ??????"
        } catch (_: Exception) {
            "??? ??? ??? ?????. ???? ???????? ??????"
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
