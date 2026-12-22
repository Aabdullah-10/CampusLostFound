package com.campuslostfound.app.repository

import com.campuslostfound.app.data.remote.AdminApi
import com.campuslostfound.app.data.remote.AdminItemDto
import com.campuslostfound.app.data.remote.AdminItemListDto
import com.campuslostfound.app.data.remote.AdminLookupDto
import com.campuslostfound.app.data.remote.AdminReportDto
import com.campuslostfound.app.data.remote.AdminReportListDto
import com.campuslostfound.app.data.remote.AdminStatsDto
import com.campuslostfound.app.data.remote.CreateItemRequestDto

class AdminRepository(private val api: AdminApi) {
    suspend fun stats(token: String): Result<AdminStatsDto> = api.stats(token)

    suspend fun reports(
        status: String,
        query: String,
        page: Int,
        limit: Int,
        token: String
    ): Result<AdminReportListDto> = api.reports(status, query, page, limit, token)

    suspend fun reportDetail(id: String, token: String): Result<AdminReportDto> = api.reportDetail(id, token)

    suspend fun approveReport(id: String, token: String): Result<AdminReportDto> = api.approveReport(id, token)

    suspend fun rejectReport(id: String, reason: String, token: String): Result<AdminReportDto> =
        api.rejectReport(id, reason, token)

    suspend fun items(
        status: String,
        query: String,
        page: Int,
        limit: Int,
        token: String
    ): Result<AdminItemListDto> = api.items(status, query, page, limit, token)

    suspend fun deliverItem(
        key: String,
        claimantName: String,
        claimantId: String,
        note: String?,
        token: String
    ): Result<AdminItemDto> = api.deliverItem(key, claimantName, claimantId, note, token)

    suspend fun updateItem(key: String, request: CreateItemRequestDto, token: String): Result<AdminItemDto> =
        api.updateItem(key, request, token)

    suspend fun deleteItem(key: String, token: String): Result<Unit?> = api.deleteItem(key, token)

    suspend fun lookups(token: String): Result<AdminLookupDto> = api.lookups(token)

    fun close() = api.close()
}
