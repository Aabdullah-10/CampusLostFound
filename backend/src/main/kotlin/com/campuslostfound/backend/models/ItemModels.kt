package com.campuslostfound.backend.models

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

@Serializable
data class CreateItemRequest(
    val type: String = "",
    val title: String = "",
    val category: String? = null,
    val description: String? = null,
    val foundAt: String? = null,
    val location: String? = null,
    val locationTags: List<String> = emptyList(),
    val custodyStatus: String? = null,
    val handoverOffice: String? = null,
    val finderName: String? = null,
    val phone: String? = null,
    val showPhone: Boolean = false,
    val imageUrl: String? = null,
    val draft: Boolean = false
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class ItemDto(
    val id: String,
    val type: String,
    val title: String,
    val description: String? = null,
    val category: String? = null,
    val location: String? = null,
    @EncodeDefault val locationTags: List<String> = emptyList(),
    val date: String? = null,
    val foundAt: String? = null,
    val contactInfo: String? = null,
    val status: String? = null,
    val custodyStatus: String? = null,
    val handoverOffice: String? = null,
    val finderName: String? = null,
    val phone: String? = null,
    @EncodeDefault val showPhone: Boolean = false,
    val imageUrl: String? = null,
    @EncodeDefault val isMine: Boolean = false,
    val createdAt: String,
    val updatedAt: String? = null,
    val publishedAt: String? = null,
    val publicationStatus: String? = null,
    val ownerName: String? = null,
    val reviewStatus: String? = null,
    val rejectReason: String? = null,
    val deliveredAt: String? = null
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class ItemFeedDto(
    @EncodeDefault val items: List<ItemDto> = emptyList(),
    @EncodeDefault val total: Int = 0,
    @EncodeDefault val limit: Int = 20,
    @EncodeDefault val offset: Int = 0
)

@Serializable
data class ImageUploadData(
    val imageUrl: String
)
