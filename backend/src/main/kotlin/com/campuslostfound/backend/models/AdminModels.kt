package com.campuslostfound.backend.models

import kotlinx.serialization.Serializable

@Serializable
data class AdminStatsDto(
    val totalUsers: Int,
    val totalReports: Int,
    val pendingReports: Int,
    val approvedReports: Int,
    val rejectedReports: Int,
    val pendingItems: Int,
    val approvedItems: Int,
    val rejectedItems: Int,
    val deliveredItems: Int,
    val totalItems: Int
)

@Serializable
data class AdminReportDto(
    val reportId: Long,
    val userId: Long,
    val reporterName: String,
    val reporterEmail: String? = null,
    val reporterPhone: String? = null,
    val lostItemId: Long? = null,
    val foundItemId: Long? = null,
    val itemKey: String? = null,
    val itemTitle: String? = null,
    val reportType: String,
    val notes: String? = null,
    val status: String,
    val reviewStatus: String,
    val rejectReason: String? = null,
    val createdAt: String,
    val reviewedAt: String? = null
)

@Serializable
data class AdminReportListDto(
    val reports: List<AdminReportDto> = emptyList(),
    val total: Int = 0,
    val limit: Int = 20,
    val offset: Int = 0
)

@Serializable
data class AdminItemDto(
    val id: String,
    val type: String,
    val title: String,
    val description: String? = null,
    val category: String? = null,
    val location: String? = null,
    val locationTags: List<String> = emptyList(),
    val date: String? = null,
    val foundAt: String? = null,
    val custodyStatus: String? = null,
    val handoverOffice: String? = null,
    val finderName: String? = null,
    val phone: String? = null,
    val imageUrl: String? = null,
    val ownerId: Long,
    val ownerName: String,
    val ownerEmail: String? = null,
    val ownerPhone: String? = null,
    val reviewStatus: String,
    val rejectReason: String? = null,
    val deliveredAt: String? = null,
    val deliveredByAdminId: Long? = null,
    val deliveryClaimantName: String? = null,
    val deliveryClaimantId: String? = null,
    val deliveryNote: String? = null,
    val createdAt: String,
    val updatedAt: String? = null,
    val publishedAt: String? = null
)

@Serializable
data class AdminItemListDto(
    val items: List<AdminItemDto> = emptyList(),
    val total: Int = 0,
    val limit: Int = 20,
    val offset: Int = 0
)

@Serializable
data class AdminLookupOptionDto(
    val value: String,
    val label: String
)

@Serializable
data class AdminLookupDto(
    val categories: List<AdminLookupOptionDto> = emptyList(),
    val locations: List<AdminLookupOptionDto> = emptyList()
)

@Serializable
data class AdminRejectRequest(
    val reason: String = ""
)

@Serializable
data class AdminDeliveryRequest(
    val claimantName: String = "",
    val claimantId: String = "",
    val note: String? = null
)
