package com.campuslostfound.app.repository

import com.campuslostfound.app.data.remote.CreateItemRequestDto
import com.campuslostfound.app.data.remote.ItemApi
import com.campuslostfound.app.data.remote.ItemDto
import com.campuslostfound.app.data.remote.ItemFeedDto

class ItemRepository(private val api: ItemApi) {
    suspend fun feed(
        query: String?,
        type: String?,
        category: String?,
        owner: String?,
        token: String?,
        publicationStatus: String? = null
    ): Result<ItemFeedDto> = api.feed(query, type, category, owner, token, publicationStatus)

    suspend fun detail(id: String, token: String?): Result<ItemDto> = api.detail(id, token)
    suspend fun createFound(request: CreateItemRequestDto, token: String): Result<ItemDto> = api.createFound(request, token)
    suspend fun updateFound(id: String, request: CreateItemRequestDto, token: String): Result<ItemDto> = api.updateFound(id, request, token)
    suspend fun publishFound(id: String, token: String): Result<ItemDto> = api.publishFound(id, token)
    suspend fun uploadImage(imageBytes: ByteArray, fileName: String, mimeType: String, token: String): Result<String> = api.uploadImage(imageBytes, fileName, mimeType, token)
    suspend fun myDrafts(token: String): Result<ItemFeedDto> = api.myDrafts(token)
    fun close() = api.close()
}
