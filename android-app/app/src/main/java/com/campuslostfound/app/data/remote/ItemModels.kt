package com.campuslostfound.app.data.remote

import kotlinx.serialization.Serializable

@Serializable
data class CreateItemRequestDto(
    val type: String,
    val title: String,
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

@Serializable
data class ItemDto(
    val id: String = "",
    val type: String = "",
    val title: String = "",
    val description: String? = null,
    val category: String? = null,
    val location: String? = null,
    val locationTags: List<String> = emptyList(),
    val date: String? = null,
    val foundAt: String? = null,
    val contactInfo: String? = null,
    val status: String? = null,
    val custodyStatus: String? = null,
    val handoverOffice: String? = null,
    val finderName: String? = null,
    val phone: String? = null,
    val showPhone: Boolean = false,
    val imageUrl: String? = null,
    val isMine: Boolean = false,
    val createdAt: String = "",
    val updatedAt: String? = null,
    val publishedAt: String? = null,
    val publicationStatus: String? = null,
    val ownerName: String? = null,
    val ownerId: Long = 0,
    val reviewStatus: String? = null,
    val rejectReason: String? = null,
    val deliveredAt: String? = null
)

@Serializable
data class ItemFeedDto(
    val items: List<ItemDto> = emptyList(),
    val total: Int = 0,
    val limit: Int = 20,
    val offset: Int = 0
)

@Serializable
data class ImageUploadDataDto(
    val imageUrl: String = ""
)
