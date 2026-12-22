package com.campuslostfound.app.data.remote

import kotlinx.serialization.Serializable

@Serializable
data class AdminStatsDto(
    val totalUsers: Int = 0,
    val totalReports: Int = 0,
    val pendingReports: Int = 0,
    val approvedReports: Int = 0,
    val rejectedReports: Int = 0,
    val pendingItems: Int = 0,
    val approvedItems: Int = 0,
    val rejectedItems: Int = 0,
    val deliveredItems: Int = 0,
    val totalItems: Int = 0
)

@Serializable
data class AdminReportDto(
    val reportId: String = "",
    val userId: Long? = null,
    val reporterName: String? = null,
    val reporterEmail: String? = null,
    val reporterPhone: String? = null,
    val lostItemId: String? = null,
    val foundItemId: String? = null,
    val itemKey: String? = null,
    val itemTitle: String? = null,
    val reportType: String? = null,
    val notes: String? = null,
    val status: String? = null,
    val reviewStatus: String? = null,
    val rejectReason: String? = null,
    val createdAt: String? = null,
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
    val id: String = "",
    val type: String = "",
    val title: String = "",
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
    val ownerId: Long? = null,
    val ownerName: String? = null,
    val ownerEmail: String? = null,
    val ownerPhone: String? = null,
    val reviewStatus: String? = null,
    val rejectReason: String? = null,
    val deliveredAt: String? = null,
    val deliveredByAdminId: Long? = null,
    val deliveryClaimantName: String? = null,
    val deliveryClaimantId: String? = null,
    val deliveryNote: String? = null,
    val createdAt: String? = null,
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
data class AdminRejectRequestDto(
    val reason: String
)

@Serializable
data class AdminDeliveryRequestDto(
    val claimantName: String,
    val claimantId: String,
    val note: String? = null
)

@Serializable
data class AdminLookupOptionDto(
    val value: String = "",
    val label: String = ""
)

@Serializable
data class AdminLookupDto(
    val categories: List<AdminLookupOptionDto> = emptyList(),
    val locations: List<AdminLookupOptionDto> = emptyList()
)
