package com.campuslostfound.backend.repositories

import com.campuslostfound.backend.database.DatabaseFactory
import com.campuslostfound.backend.models.AdminItemDto
import com.campuslostfound.backend.models.AdminItemListDto
import com.campuslostfound.backend.models.AdminReportDto
import com.campuslostfound.backend.models.AdminReportListDto
import com.campuslostfound.backend.models.AdminStatsDto
import java.sql.Connection
import java.sql.PreparedStatement
import java.sql.ResultSet
import java.sql.Statement
import java.sql.Timestamp
import java.sql.Types
import java.time.Instant

enum class AdminMutationResult {
    SUCCESS,
    NOT_FOUND,
    INVALID_STATE
}

open class AdminRepository {
    open fun stats(): AdminStatsDto =
        DatabaseFactory.connection().use { connection ->
            connection.prepareStatement(
                """
                SELECT
                    (SELECT COUNT(*) FROM dbo.Users) AS TotalUsers,
                    (SELECT COUNT(*) FROM dbo.Reports) AS TotalReports,
                    (SELECT COUNT(*) FROM dbo.Reports WHERE LOWER(ReviewStatus) = N'pending') AS PendingReports,
                    (SELECT COUNT(*) FROM dbo.Reports WHERE LOWER(ReviewStatus) = N'approved') AS ApprovedReports,
                    (SELECT COUNT(*) FROM dbo.Reports WHERE LOWER(ReviewStatus) = N'rejected') AS RejectedReports,
                    (SELECT COUNT(*) FROM dbo.LostItems WHERE LOWER(ReviewStatus) = N'pending') +
                        (SELECT COUNT(*) FROM dbo.FoundItems WHERE LOWER(ReviewStatus) = N'pending') AS PendingItems,
                    (SELECT COUNT(*) FROM dbo.LostItems WHERE LOWER(ReviewStatus) = N'approved') +
                        (SELECT COUNT(*) FROM dbo.FoundItems WHERE LOWER(ReviewStatus) = N'approved') AS ApprovedItems,
                    (SELECT COUNT(*) FROM dbo.LostItems WHERE LOWER(ReviewStatus) = N'rejected') +
                        (SELECT COUNT(*) FROM dbo.FoundItems WHERE LOWER(ReviewStatus) = N'rejected') AS RejectedItems,
                    (SELECT COUNT(*) FROM dbo.LostItems WHERE DeliveredAt IS NOT NULL) +
                        (SELECT COUNT(*) FROM dbo.FoundItems WHERE DeliveredAt IS NOT NULL) AS DeliveredItems,
                    (SELECT COUNT(*) FROM dbo.LostItems) + (SELECT COUNT(*) FROM dbo.FoundItems) AS TotalItems
                """.trimIndent()
            ).use { statement ->
                statement.executeQuery().use { resultSet ->
                    if (resultSet.next()) {
                        AdminStatsDto(
                            totalUsers = resultSet.getInt("TotalUsers"),
                            totalReports = resultSet.getInt("TotalReports"),
                            pendingReports = resultSet.getInt("PendingReports"),
                            approvedReports = resultSet.getInt("ApprovedReports"),
                            rejectedReports = resultSet.getInt("RejectedReports"),
                            pendingItems = resultSet.getInt("PendingItems"),
                            approvedItems = resultSet.getInt("ApprovedItems"),
                            rejectedItems = resultSet.getInt("RejectedItems"),
                            deliveredItems = resultSet.getInt("DeliveredItems"),
                            totalItems = resultSet.getInt("TotalItems")
                        )
                    } else {
                        AdminStatsDto(0, 0, 0, 0, 0, 0, 0, 0, 0, 0)
                    }
                }
            }
        }

    open fun reports(status: String?, query: String?, limit: Int, offset: Int): AdminReportListDto {
        val (whereClause, params) = reportWhere(status, query)
        val total = DatabaseFactory.connection().use { connection ->
            connection.prepareStatement(
                """
                SELECT COUNT(*) AS ReportCount
                FROM dbo.Reports AS r
                INNER JOIN dbo.Users AS u ON u.UserId = r.UserId
                LEFT JOIN dbo.FoundItems AS fi ON fi.FoundItemId = r.FoundItemId
                LEFT JOIN dbo.LostItems AS li ON li.LostItemId = r.LostItemId
                $whereClause
                """.trimIndent()
            ).use { statement ->
                bind(statement, params)
                statement.executeQuery().use { resultSet ->
                    if (resultSet.next()) resultSet.getInt("ReportCount") else 0
                }
            }
        }
        val reports = DatabaseFactory.connection().use { connection ->
            connection.prepareStatement(
                """
                SELECT r.ReportId, r.UserId, u.FullName AS ReporterName, u.Email AS ReporterEmail, u.PhoneNumber AS ReporterPhone,
                       r.LostItemId, r.FoundItemId,
                       CASE
                           WHEN r.FoundItemId IS NOT NULL THEN CONCAT(N'found-', CAST(r.FoundItemId AS NVARCHAR(30)))
                           WHEN r.LostItemId IS NOT NULL THEN CONCAT(N'lost-', CAST(r.LostItemId AS NVARCHAR(30)))
                           ELSE NULL
                       END AS ItemKey,
                       COALESCE(fi.Title, li.Title) AS ItemTitle,
                       r.ReportType, r.Notes, r.Status, r.ReviewStatus, r.RejectReason, r.CreatedAt, r.ReviewedAt
                FROM dbo.Reports AS r
                INNER JOIN dbo.Users AS u ON u.UserId = r.UserId
                LEFT JOIN dbo.FoundItems AS fi ON fi.FoundItemId = r.FoundItemId
                LEFT JOIN dbo.LostItems AS li ON li.LostItemId = r.LostItemId
                $whereClause
                ORDER BY r.CreatedAt DESC, r.ReportId DESC
                OFFSET ? ROWS FETCH NEXT ? ROWS ONLY
                """.trimIndent()
            ).use { statement ->
                bind(statement, params + listOf(offset, limit))
                statement.executeQuery().use { resultSet ->
                    val result = mutableListOf<AdminReportDto>()
                    while (resultSet.next()) {
                        result += mapReport(resultSet)
                    }
                    result
                }
            }
        }
        return AdminReportListDto(reports = reports, total = total, limit = limit, offset = offset)
    }

    open fun report(reportId: Long): AdminReportDto? =
        DatabaseFactory.connection().use { connection ->
            connection.prepareStatement(
                """
                SELECT r.ReportId, r.UserId, u.FullName AS ReporterName, u.Email AS ReporterEmail, u.PhoneNumber AS ReporterPhone,
                       r.LostItemId, r.FoundItemId,
                       CASE
                           WHEN r.FoundItemId IS NOT NULL THEN CONCAT(N'found-', CAST(r.FoundItemId AS NVARCHAR(30)))
                           WHEN r.LostItemId IS NOT NULL THEN CONCAT(N'lost-', CAST(r.LostItemId AS NVARCHAR(30)))
                           ELSE NULL
                       END AS ItemKey,
                       COALESCE(fi.Title, li.Title) AS ItemTitle,
                       r.ReportType, r.Notes, r.Status, r.ReviewStatus, r.RejectReason, r.CreatedAt, r.ReviewedAt
                FROM dbo.Reports AS r
                INNER JOIN dbo.Users AS u ON u.UserId = r.UserId
                LEFT JOIN dbo.FoundItems AS fi ON fi.FoundItemId = r.FoundItemId
                LEFT JOIN dbo.LostItems AS li ON li.LostItemId = r.LostItemId
                WHERE r.ReportId = ?
                """.trimIndent()
            ).use { statement ->
                statement.setLong(1, reportId)
                statement.executeQuery().use { resultSet ->
                    if (resultSet.next()) mapReport(resultSet) else null
                }
            }
        }

    open fun approveReport(reportId: Long, adminId: Long): AdminMutationResult =
        mutateReport(reportId, adminId, "approved", null, "APPROVED")

    open fun rejectReport(reportId: Long, adminId: Long, reason: String): AdminMutationResult =
        mutateReport(reportId, adminId, "rejected", reason, "REJECTED")

    open fun items(status: String?, query: String?, limit: Int, offset: Int): AdminItemListDto {
        val (whereClause, params) = itemWhere(status, query)
        val total = DatabaseFactory.connection().use { connection ->
            connection.prepareStatement(
                """
                SELECT COUNT(*) AS ItemCount
                FROM (
                    $ITEM_UNION_QUERY
                ) AS Items
                $whereClause
                """.trimIndent()
            ).use { statement ->
                bind(statement, params)
                statement.executeQuery().use { resultSet ->
                    if (resultSet.next()) resultSet.getInt("ItemCount") else 0
                }
            }
        }
        val items = DatabaseFactory.connection().use { connection ->
            connection.prepareStatement(
                """
                SELECT *
                FROM (
                    $ITEM_UNION_QUERY
                ) AS Items
                $whereClause
                ORDER BY CreatedAt DESC, ItemKey DESC
                OFFSET ? ROWS FETCH NEXT ? ROWS ONLY
                """.trimIndent()
            ).use { statement ->
                bind(statement, params + listOf(offset, limit))
                statement.executeQuery().use { resultSet ->
                    val result = mutableListOf<AdminItemDto>()
                    while (resultSet.next()) {
                        result += mapItem(resultSet)
                    }
                    result
                }
            }
        }
        return AdminItemListDto(items = items, total = total, limit = limit, offset = offset)
    }

    open fun item(key: String): AdminItemDto? =
        DatabaseFactory.connection().use { connection ->
            connection.prepareStatement(
                """
                SELECT *
                FROM (
                    $ITEM_UNION_QUERY
                ) AS Items
                WHERE ItemKey = ?
                """.trimIndent()
            ).use { statement ->
                statement.setString(1, key)
                statement.executeQuery().use { resultSet ->
                    if (resultSet.next()) mapItem(resultSet) else null
                }
            }
        }

    open fun deliverItem(
        key: String,
        adminId: Long,
        claimantName: String,
        claimantId: String,
        note: String?
    ): AdminMutationResult {
        val ref = parseItemRef(key) ?: return AdminMutationResult.NOT_FOUND
        return DatabaseFactory.connection().use { connection ->
            val originalAutoCommit = connection.autoCommit
            connection.autoCommit = false
            try {
                connection.prepareStatement(
                    """
                    SELECT ReviewStatus, DeliveredAt
                    FROM dbo.${ref.table} WITH (UPDLOCK, ROWLOCK)
                    WHERE ${ref.idColumn} = ?
                    """.trimIndent()
                ).use { statement ->
                    statement.setLong(1, ref.id)
                    statement.executeQuery().use { resultSet ->
                        if (!resultSet.next()) {
                            connection.rollback()
                            return AdminMutationResult.NOT_FOUND
                        }
                        val reviewStatus = resultSet.getString("ReviewStatus")?.lowercase()
                        val deliveredAt = resultSet.getTimestamp("DeliveredAt")
                        if (reviewStatus != "approved" || deliveredAt != null) {
                            connection.rollback()
                            return AdminMutationResult.INVALID_STATE
                        }
                    }
                }
                connection.prepareStatement(
                    """
                    UPDATE dbo.${ref.table}
                    SET DeliveredByAdminId = ?, DeliveredAt = SYSUTCDATETIME(), DeliveryClaimantName = ?,
                        DeliveryClaimantId = ?, DeliveryNote = ?
                    WHERE ${ref.idColumn} = ?
                    """.trimIndent()
                ).use { statement ->
                    statement.setLong(1, adminId)
                    statement.setString(2, claimantName)
                    statement.setString(3, claimantId)
                    setNullableString(statement, 4, note)
                    statement.setLong(5, ref.id)
                    statement.executeUpdate()
                }
                connection.commit()
                AdminMutationResult.SUCCESS
            } catch (e: Exception) {
                connection.rollback()
                throw e
            } finally {
                connection.autoCommit = originalAutoCommit
            }
        }
    }

    open fun updateFoundItem(
        itemId: Long,
        title: String,
        description: String?,
        category: String,
        location: String?,
        locationTags: String?,
        foundAt: Instant,
        status: String,
        handoverOffice: String?,
        imageUrl: String?,
        finderName: String,
        phone: String?,
        showPhone: Boolean,
        publicationStatus: String,
        publishedAt: Instant?
    ): Boolean =
        DatabaseFactory.connection().use { connection ->
            connection.prepareStatement(
                """
                UPDATE dbo.FoundItems
                SET Title = ?, Description = ?, Category = ?, Location = ?, LocationTags = ?, FoundDate = ?,
                    HandoverInfo = NULL, HandoverOffice = ?, Status = ?, PublicationStatus = ?, PublishedAt = ?,
                    UpdatedAt = SYSUTCDATETIME(), ImageUrl = ?, FinderName = ?, Phone = ?, ShowPhone = ?
                WHERE FoundItemId = ?
                """.trimIndent()
            ).use { statement ->
                statement.setString(1, title)
                setNullableString(statement, 2, description)
                statement.setString(3, category)
                setNullableString(statement, 4, location)
                setNullableString(statement, 5, locationTags)
                statement.setTimestamp(6, Timestamp.from(foundAt))
                setNullableString(statement, 7, handoverOffice)
                statement.setString(8, status)
                statement.setString(9, publicationStatus)
                if (publishedAt == null) statement.setNull(10, Types.TIMESTAMP) else statement.setTimestamp(10, Timestamp.from(publishedAt))
                setNullableString(statement, 11, imageUrl)
                statement.setString(12, finderName)
                setNullableString(statement, 13, phone)
                statement.setBoolean(14, showPhone)
                statement.setLong(15, itemId)
                statement.executeUpdate() == 1
            }
        }

    open fun updateLostItem(
        itemId: Long,
        title: String,
        description: String?,
        category: String,
        location: String?,
        lostDate: Instant,
        status: String
    ): Boolean =
        DatabaseFactory.connection().use { connection ->
            connection.prepareStatement(
                """
                UPDATE dbo.LostItems
                SET Title = ?, Description = ?, Category = ?, Location = ?, LostDate = ?, Status = ?
                WHERE LostItemId = ?
                """.trimIndent()
            ).use { statement ->
                statement.setString(1, title)
                setNullableString(2, description, statement)
                statement.setString(3, category)
                setNullableString(4, location, statement)
                statement.setTimestamp(5, Timestamp.from(lostDate))
                statement.setString(6, status)
                statement.setLong(7, itemId)
                statement.executeUpdate() == 1
            }
        }

    open fun deleteItem(key: String): Boolean {
        val ref = parseItemRef(key) ?: return false
        return DatabaseFactory.connection().use { connection ->
            val originalAutoCommit = connection.autoCommit
            connection.autoCommit = false
            try {
                connection.prepareStatement("UPDATE dbo.Reports SET FoundItemId = NULL WHERE FoundItemId = ?").use { statement ->
                    statement.setLong(1, ref.id)
                    statement.executeUpdate()
                }
                connection.prepareStatement("UPDATE dbo.Reports SET LostItemId = NULL WHERE LostItemId = ?").use { statement ->
                    statement.setLong(1, ref.id)
                    statement.executeUpdate()
                }
                val deleted = connection.prepareStatement("DELETE FROM dbo.${ref.table} WHERE ${ref.idColumn} = ?").use { statement ->
                    statement.setLong(1, ref.id)
                    statement.executeUpdate()
                }
                connection.commit()
                deleted == 1
            } catch (e: Exception) {
                connection.rollback()
                throw e
            } finally {
                connection.autoCommit = originalAutoCommit
            }
        }
    }

    private fun mutateReport(
        reportId: Long,
        adminId: Long,
        reviewStatus: String,
        reason: String?,
        status: String
    ): AdminMutationResult =
        DatabaseFactory.connection().use { connection ->
            val originalAutoCommit = connection.autoCommit
            connection.autoCommit = false
            try {
                val current = connection.prepareStatement(
                    """
                    SELECT ReviewStatus, LostItemId, FoundItemId
                    FROM dbo.Reports WITH (UPDLOCK, ROWLOCK)
                    WHERE ReportId = ?
                    """.trimIndent()
                ).use { statement ->
                    statement.setLong(1, reportId)
                    statement.executeQuery().use { resultSet ->
                        if (!resultSet.next()) {
                            null
                        } else {
                            ReportState(
                                reviewStatus = resultSet.getString("ReviewStatus"),
                                lostItemId = nullableLong(resultSet, "LostItemId"),
                                foundItemId = nullableLong(resultSet, "FoundItemId")
                            )
                        }
                    }
                }
                if (current == null) {
                    connection.rollback()
                    return AdminMutationResult.NOT_FOUND
                }
                if (current.reviewStatus?.lowercase() != "pending") {
                    connection.rollback()
                    return AdminMutationResult.INVALID_STATE
                }
                connection.prepareStatement(
                    """
                    UPDATE dbo.Reports
                    SET ReviewStatus = ?, RejectReason = ?, Status = ?, ReviewedByAdminId = ?, ReviewedAt = SYSUTCDATETIME()
                    WHERE ReportId = ?
                    """.trimIndent()
                ).use { statement ->
                    statement.setString(1, reviewStatus)
                    setNullableString(statement, 2, reason)
                    statement.setString(3, status)
                    statement.setLong(4, adminId)
                    statement.setLong(5, reportId)
                    statement.executeUpdate()
                }
                updateItemReview(connection, current.lostItemId, current.foundItemId, reviewStatus, reason)
                connection.commit()
                AdminMutationResult.SUCCESS
            } catch (e: Exception) {
                connection.rollback()
                throw e
            } finally {
                connection.autoCommit = originalAutoCommit
            }
        }

    private fun updateItemReview(
        connection: Connection,
        lostItemId: Long?,
        foundItemId: Long?,
        reviewStatus: String,
        reason: String?
    ) {
        if (foundItemId != null) {
            connection.prepareStatement(
                """
                UPDATE dbo.FoundItems SET ReviewStatus = ?, RejectReason = ? WHERE FoundItemId = ?
                """.trimIndent()
            ).use { statement ->
                statement.setString(1, reviewStatus)
                setNullableString(statement, 2, reason)
                statement.setLong(3, foundItemId)
                statement.executeUpdate()
            }
        }
        if (lostItemId != null) {
            connection.prepareStatement(
                """
                UPDATE dbo.LostItems SET ReviewStatus = ?, RejectReason = ? WHERE LostItemId = ?
                """.trimIndent()
            ).use { statement ->
                statement.setString(1, reviewStatus)
                setNullableString(statement, 2, reason)
                statement.setLong(3, lostItemId)
                statement.executeUpdate()
            }
        }
    }

    private fun reportWhere(status: String?, query: String?): Pair<String, List<Any>> {
        val clauses = mutableListOf<String>()
        val params = mutableListOf<Any>()
        if (!status.isNullOrBlank() && status != "all") {
            clauses += "LOWER(r.ReviewStatus) = ?"
            params += status.lowercase()
        }
        if (!query.isNullOrBlank()) {
            val pattern = "%${escapeLike(query.trim())}%"
            clauses += """(COALESCE(fi.Title, li.Title) LIKE ? ESCAPE '\' OR fi.Title LIKE ? ESCAPE '\' OR li.Title LIKE ? ESCAPE '\' OR u.FullName LIKE ? ESCAPE '\' OR r.Notes LIKE ? ESCAPE '\')"""
            repeat(5) { params += pattern }
        }
        val whereClause = if (clauses.isEmpty()) "" else "WHERE ${clauses.joinToString(" AND ")}"
        return whereClause to params
    }

    private fun itemWhere(status: String?, query: String?): Pair<String, List<Any>> {
        val clauses = mutableListOf<String>()
        val params = mutableListOf<Any>()
        if (!status.isNullOrBlank() && status != "all") {
            if (status == "delivered") {
                clauses += "DeliveredAt IS NOT NULL"
            } else {
                clauses += "LOWER(ReviewStatus) = ?"
                params += status.lowercase()
            }
        }
        if (!query.isNullOrBlank()) {
            val pattern = "%${escapeLike(query.trim())}%"
            clauses += """(Title LIKE ? ESCAPE '\' OR OwnerName LIKE ? ESCAPE '\' OR Description LIKE ? ESCAPE '\' OR RejectReason LIKE ? ESCAPE '\' OR DeliveryNote LIKE ? ESCAPE '\')"""
            repeat(5) { params += pattern }
        }
        val whereClause = if (clauses.isEmpty()) "" else "WHERE ${clauses.joinToString(" AND ")}"
        return whereClause to params
    }

    private fun bind(statement: PreparedStatement, params: List<Any>) {
        params.forEachIndexed { index, value ->
            statement.setObject(index + 1, value)
        }
    }

    private fun setNullableString(statement: PreparedStatement, index: Int, value: String?) {
        if (value == null) statement.setNull(index, Types.NVARCHAR) else statement.setString(index, value)
    }

    private fun setNullableString(index: Int, value: String?, statement: PreparedStatement) =
        setNullableString(statement, index, value)

    private fun escapeLike(value: String): String =
        value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")

    private fun mapReport(resultSet: ResultSet): AdminReportDto {
        val createdAt = resultSet.getTimestamp("CreatedAt")
        val reviewedAt = resultSet.getTimestamp("ReviewedAt")
        return AdminReportDto(
            reportId = resultSet.getLong("ReportId"),
            userId = resultSet.getLong("UserId"),
            reporterName = resultSet.getString("ReporterName") ?: "",
            reporterEmail = resultSet.getString("ReporterEmail"),
            reporterPhone = resultSet.getString("ReporterPhone"),
            lostItemId = nullableLong(resultSet, "LostItemId"),
            foundItemId = nullableLong(resultSet, "FoundItemId"),
            itemKey = resultSet.getString("ItemKey"),
            itemTitle = resultSet.getString("ItemTitle"),
            reportType = resultSet.getString("ReportType") ?: "",
            notes = resultSet.getString("Notes"),
            status = resultSet.getString("Status") ?: "",
            reviewStatus = resultSet.getString("ReviewStatus") ?: "pending",
            rejectReason = resultSet.getString("RejectReason"),
            createdAt = createdAt?.toInstant()?.toString() ?: "",
            reviewedAt = reviewedAt?.toInstant()?.toString()
        )
    }

    private fun mapItem(resultSet: ResultSet): AdminItemDto {
        val itemDate = resultSet.getTimestamp("ItemDate")?.toInstant()?.toString()
        val createdAt = resultSet.getTimestamp("CreatedAt")
        val updatedAt = resultSet.getTimestamp("UpdatedAt")
        val publishedAt = resultSet.getTimestamp("PublishedAt")
        val deliveredAt = resultSet.getTimestamp("DeliveredAt")
        return AdminItemDto(
            id = resultSet.getString("ItemKey") ?: "",
            type = resultSet.getString("ItemType") ?: "",
            title = resultSet.getString("Title") ?: "",
            description = resultSet.getString("Description"),
            category = resultSet.getString("Category"),
            location = resultSet.getString("Location"),
            locationTags = parseTags(resultSet.getString("LocationTags")),
            date = itemDate,
            foundAt = itemDate,
            custodyStatus = resultSet.getString("Status"),
            handoverOffice = resultSet.getString("HandoverOffice"),
            finderName = resultSet.getString("FinderName"),
            phone = resultSet.getString("Phone"),
            imageUrl = resultSet.getString("ImageUrl"),
            ownerId = resultSet.getLong("OwnerId"),
            ownerName = resultSet.getString("OwnerName") ?: "",
            ownerEmail = resultSet.getString("OwnerEmail"),
            ownerPhone = resultSet.getString("OwnerPhone"),
            reviewStatus = resultSet.getString("ReviewStatus") ?: "pending",
            rejectReason = resultSet.getString("RejectReason"),
            deliveredAt = deliveredAt?.toInstant()?.toString(),
            deliveredByAdminId = nullableLong(resultSet, "DeliveredByAdminId"),
            deliveryClaimantName = resultSet.getString("DeliveryClaimantName"),
            deliveryClaimantId = resultSet.getString("DeliveryClaimantId"),
            deliveryNote = resultSet.getString("DeliveryNote"),
            createdAt = createdAt?.toInstant()?.toString() ?: "",
            updatedAt = updatedAt?.toInstant()?.toString(),
            publishedAt = publishedAt?.toInstant()?.toString()
        )
    }

    private fun nullableLong(resultSet: ResultSet, column: String): Long? =
        resultSet.getObject(column)?.toString()?.toLongOrNull()

    private fun parseTags(raw: String?): List<String> =
        raw?.split("|")?.map { it.trim() }?.filter { it.isNotBlank() } ?: emptyList()

    private fun parseItemRef(key: String): ItemRef? {
        val parts = key.split("-", limit = 2)
        if (parts.size != 2) return null
        val type = parts[0].lowercase()
        val table = when (type) {
            "found" -> "FoundItems"
            "lost" -> "LostItems"
            else -> return null
        }
        val id = parts[1].toLongOrNull() ?: return null
        val idColumn = if (type == "found") "FoundItemId" else "LostItemId"
        return ItemRef(type, table, idColumn, id)
    }

    private data class ReportState(
        val reviewStatus: String?,
        val lostItemId: Long?,
        val foundItemId: Long?
    )

    private data class ItemRef(
        val type: String,
        val table: String,
        val idColumn: String,
        val id: Long
    )

    private companion object {
        const val ITEM_UNION_QUERY = """
            SELECT CONCAT(N'found-', CAST(f.FoundItemId AS NVARCHAR(30))) AS ItemKey,
                   N'found' AS ItemType, f.FoundItemId AS ItemId, f.Title, f.Description, f.Category, f.Location,
                   f.LocationTags, f.FoundDate AS ItemDate, f.Status, f.HandoverOffice, f.FinderName, f.Phone,
                   f.ImageUrl, f.ReviewStatus, f.RejectReason, f.DeliveredAt, f.DeliveredByAdminId,
                   f.DeliveryClaimantName, f.DeliveryClaimantId, f.DeliveryNote, f.CreatedAt, f.UpdatedAt, f.PublishedAt,
                   u.FullName AS OwnerName, u.Email AS OwnerEmail, u.PhoneNumber AS OwnerPhone, f.UserId AS OwnerId
            FROM dbo.FoundItems AS f
            INNER JOIN dbo.Users AS u ON u.UserId = f.UserId
            UNION ALL
            SELECT CONCAT(N'lost-', CAST(l.LostItemId AS NVARCHAR(30))) AS ItemKey,
                   N'lost' AS ItemType, l.LostItemId AS ItemId, l.Title, l.Description, l.Category, l.Location,
                   CAST(NULL AS NVARCHAR(300)) AS LocationTags, l.LostDate AS ItemDate, l.Status,
                   CAST(NULL AS NVARCHAR(200)) AS HandoverOffice, l.FinderName, l.Phone, l.ImageUrl,
                   l.ReviewStatus, l.RejectReason, l.DeliveredAt, l.DeliveredByAdminId,
                   l.DeliveryClaimantName, l.DeliveryClaimantId, l.DeliveryNote, l.CreatedAt,
                   CAST(NULL AS DATETIME2(3)) AS UpdatedAt, l.CreatedAt AS PublishedAt,
                   u.FullName AS OwnerName, u.Email AS OwnerEmail, u.PhoneNumber AS OwnerPhone, l.UserId AS OwnerId
            FROM dbo.LostItems AS l
            INNER JOIN dbo.Users AS u ON u.UserId = l.UserId
        """
    }
}
