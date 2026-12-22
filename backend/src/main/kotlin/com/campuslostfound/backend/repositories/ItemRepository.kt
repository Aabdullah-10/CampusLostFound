package com.campuslostfound.backend.repositories

import com.campuslostfound.backend.database.DatabaseFactory
import com.campuslostfound.backend.models.ItemDto
import java.sql.PreparedStatement
import java.sql.ResultSet
import java.sql.Statement
import java.sql.Timestamp
import java.time.Instant

open class ItemRepository {
    open fun findAll(
        type: String?,
        query: String?,
        location: String?,
        category: String?,
        ownerId: Long?,
        requesterUserId: Long?,
        limit: Int,
        offset: Int,
        publicationStatus: String? = "PUBLISHED",
        reviewStatus: String? = null,
        excludeDelivered: Boolean = false
    ): Pair<List<ItemDto>, Int> {
        val (whereClause, params) = buildWhere(type, query, location, category, ownerId, publicationStatus, reviewStatus, excludeDelivered)
        val total = count(whereClause, params)
        val items = DatabaseFactory.connection().use { connection ->
            val sql = """
                SELECT ItemKey, ItemType, ItemId, Title, Description, Category, Location, LocationTags, ItemDate, ContactInfo, Status, PublicationStatus, HandoverOffice, CreatedAt, UpdatedAt, PublishedAt, OwnerName, OwnerId, ImageUrl, FinderName, Phone, ShowPhone, ReviewStatus, RejectReason, DeliveredAt
                FROM (
                    $UNION_QUERY
                ) AS Items
                $whereClause
                ORDER BY COALESCE(PublishedAt, CreatedAt) DESC, ItemKey DESC
                OFFSET ? ROWS FETCH NEXT ? ROWS ONLY
            """.trimIndent()
            connection.prepareStatement(sql).use { statement ->
                bind(statement, params + listOf(offset, limit))
                statement.executeQuery().use { resultSet ->
                    val result = mutableListOf<ItemDto>()
                    while (resultSet.next()) {
                        result += map(resultSet, requesterUserId)
                    }
                    result
                }
            }
        }
        return items to total
    }

    open fun findByKey(key: String, requesterUserId: Long?): ItemDto? {
        val parts = key.split("-", limit = 2)
        if (parts.size != 2) return null
        val table = when (parts[0]) {
            "lost" -> "LostItems"
            "found" -> "FoundItems"
            else -> return null
        }
        val id = parts[1].toLongOrNull() ?: return null
        val dateColumn = if (table == "LostItems") "LostDate" else "FoundDate"
        val idColumn = if (table == "LostItems") "LostItemId" else "FoundItemId"
        val contactColumn = if (table == "LostItems") "ContactInfo" else "HandoverInfo"
        val locationTagsExpr = if (table == "FoundItems") "i.LocationTags" else "CAST(NULL AS NVARCHAR(300))"
        val publicationStatusExpr = if (table == "FoundItems") "i.PublicationStatus" else "N'PUBLISHED'"
        val handoverOfficeExpr = if (table == "FoundItems") "i.HandoverOffice" else "CAST(NULL AS NVARCHAR(200))"
        val updatedAtExpr = if (table == "FoundItems") "i.UpdatedAt" else "CAST(NULL AS DATETIME2(3))"
        val publishedAtExpr = if (table == "FoundItems") "i.PublishedAt" else "i.CreatedAt"
        return DatabaseFactory.connection().use { connection ->
            connection.prepareStatement(
                """
                SELECT TOP (1) ? AS ItemKey, ? AS ItemType, i.$idColumn AS ItemId, i.Title, i.Description,
                       i.Category, i.Location, $locationTagsExpr AS LocationTags, i.$dateColumn AS ItemDate, i.$contactColumn AS ContactInfo, i.Status,
                       $publicationStatusExpr AS PublicationStatus, $handoverOfficeExpr AS HandoverOffice,
                        i.CreatedAt, $updatedAtExpr AS UpdatedAt, $publishedAtExpr AS PublishedAt,
                        u.FullName AS OwnerName, i.UserId AS OwnerId, i.ImageUrl, i.FinderName, i.Phone, i.ShowPhone,
                        i.ReviewStatus, i.RejectReason, i.DeliveredAt
                FROM dbo.$table AS i
                INNER JOIN dbo.Users AS u ON u.UserId = i.UserId
                WHERE i.$idColumn = ?
                """.trimIndent()
            ).use { statement ->
                statement.setString(1, key)
                statement.setString(2, parts[0])
                statement.setLong(3, id)
                statement.executeQuery().use { resultSet ->
                    if (resultSet.next()) map(resultSet, requesterUserId) else null
                }
            }
        }
    }

    open fun createFound(
        ownerId: Long,
        title: String,
        description: String?,
        category: String?,
        location: String?,
        locationTags: String?,
        foundAt: Instant,
        contactInfo: String?,
        handoverOffice: String?,
        status: String,
        publicationStatus: String,
        publishedAt: Instant?,
        imageUrl: String?,
        finderName: String,
        phone: String?,
        showPhone: Boolean
    ): ItemDto {
        DatabaseFactory.connection().use { connection ->
            connection.prepareStatement(
                """
                INSERT INTO dbo.FoundItems (
                    UserId, Title, Description, Category, Location, LocationTags, FoundDate, HandoverInfo, HandoverOffice, Status,
                    PublicationStatus, PublishedAt, UpdatedAt, ImageUrl, FinderName, Phone, ShowPhone, CreatedAt, ReviewStatus
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, SYSUTCDATETIME(), ?, ?, ?, ?, SYSUTCDATETIME(), N'pending');
                """.trimIndent(),
                Statement.RETURN_GENERATED_KEYS
            ).use { statement ->
                statement.setLong(1, ownerId)
                statement.setString(2, title)
                statement.setString(3, description)
                statement.setString(4, category)
                statement.setString(5, location)
                statement.setString(6, locationTags)
                statement.setTimestamp(7, Timestamp.from(foundAt))
                statement.setString(8, contactInfo)
                statement.setString(9, handoverOffice)
                statement.setString(10, status)
                statement.setString(11, publicationStatus)
                if (publishedAt != null) statement.setTimestamp(12, Timestamp.from(publishedAt)) else statement.setNull(12, java.sql.Types.TIMESTAMP)
                statement.setString(13, imageUrl)
                statement.setString(14, finderName)
                statement.setString(15, phone)
                statement.setBoolean(16, showPhone)
                statement.executeUpdate()
                statement.generatedKeys.use { keys ->
                    if (keys.next()) {
                        val id = keys.getLong(1)
                        return findByKey("found-$id", ownerId) ?: error("Failed to load created item")
                    }
                }
            }
        }
        throw IllegalStateException("Failed to create item")
    }

    open fun updateFoundDraft(
        itemId: Long,
        ownerId: Long,
        title: String,
        description: String?,
        category: String?,
        location: String?,
        locationTags: String?,
        foundAt: Instant,
        contactInfo: String?,
        handoverOffice: String?,
        status: String,
        publicationStatus: String,
        publishedAt: Instant?,
        imageUrl: String?,
        finderName: String,
        phone: String?,
        showPhone: Boolean
    ): ItemDto? {
        DatabaseFactory.connection().use { connection ->
            connection.prepareStatement(
                """
                UPDATE dbo.FoundItems
                SET Title = ?, Description = ?, Category = ?, Location = ?, LocationTags = ?, FoundDate = ?,
                    HandoverInfo = ?, HandoverOffice = ?, Status = ?, PublicationStatus = ?, PublishedAt = ?, UpdatedAt = SYSUTCDATETIME(),
                    ImageUrl = ?, FinderName = ?, Phone = ?, ShowPhone = ?
                WHERE FoundItemId = ? AND UserId = ?
                """.trimIndent()
            ).use { statement ->
                statement.setString(1, title)
                statement.setString(2, description)
                statement.setString(3, category)
                statement.setString(4, location)
                statement.setString(5, locationTags)
                statement.setTimestamp(6, Timestamp.from(foundAt))
                statement.setString(7, contactInfo)
                statement.setString(8, handoverOffice)
                statement.setString(9, status)
                statement.setString(10, publicationStatus)
                if (publishedAt != null) statement.setTimestamp(11, Timestamp.from(publishedAt)) else statement.setNull(11, java.sql.Types.TIMESTAMP)
                statement.setString(12, imageUrl)
                statement.setString(13, finderName)
                statement.setString(14, phone)
                statement.setBoolean(15, showPhone)
                statement.setLong(16, itemId)
                statement.setLong(17, ownerId)
                val updated = statement.executeUpdate()
                if (updated != 1) return null
            }
        }
        return findByKey("found-$itemId", ownerId)
    }

    open fun publishFoundDraft(itemId: Long, ownerId: Long): ItemDto? {
        DatabaseFactory.connection().use { connection ->
            connection.prepareStatement(
                """
                UPDATE dbo.FoundItems
                SET PublicationStatus = N'PUBLISHED',
                    PublishedAt = COALESCE(PublishedAt, SYSUTCDATETIME()),
                    UpdatedAt = SYSUTCDATETIME()
                WHERE FoundItemId = ? AND UserId = ?
                """.trimIndent()
            ).use { statement ->
                statement.setLong(1, itemId)
                statement.setLong(2, ownerId)
                if (statement.executeUpdate() != 1) return null
            }
        }
        return findByKey("found-$itemId", ownerId)
    }

    private fun count(whereClause: String, params: List<Any>): Int =
        DatabaseFactory.connection().use { connection ->
            connection.prepareStatement(
                """
                SELECT COUNT(*) AS ItemCount
                FROM (
                    $UNION_QUERY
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

    private fun buildWhere(type: String?, query: String?, location: String?, category: String?, ownerId: Long?, publicationStatus: String?, reviewStatus: String?, excludeDelivered: Boolean): Pair<String, List<Any>> {
        val clauses = mutableListOf<String>()
        val params = mutableListOf<Any>()
        if (!type.isNullOrBlank() && type != "all") {
            clauses += "ItemType = ?"
            params += type
        }
        if (!query.isNullOrBlank()) {
            val pattern = "%${escapeLike(query.trim())}%"
            clauses += "(Title LIKE ? ESCAPE '\\' OR Description LIKE ? ESCAPE '\\' OR Location LIKE ? ESCAPE '\\')"
            params.addAll(listOf(pattern, pattern, pattern))
        }
        if (!location.isNullOrBlank()) {
            clauses += "Location LIKE ? ESCAPE '\\'"
            params += "%${escapeLike(location.trim())}%"
        }
        if (!category.isNullOrBlank()) {
            clauses += "Category = ?"
            params += category
        }
        if (ownerId != null) {
            clauses += "OwnerId = ?"
            params += ownerId
        }
        if (!publicationStatus.isNullOrBlank()) {
            clauses += "PublicationStatus = ?"
            params += publicationStatus
        }
        if (!reviewStatus.isNullOrBlank()) {
            clauses += "ReviewStatus = ?"
            params += reviewStatus
        }
        if (excludeDelivered) {
            clauses += "DeliveredAt IS NULL"
        }
        val whereClause = if (clauses.isEmpty()) "" else "WHERE ${clauses.joinToString(" AND ")}"
        return whereClause to params
    }

    private fun escapeLike(value: String): String =
        value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")

    private fun bind(statement: PreparedStatement, params: List<Any>) {
        params.forEachIndexed { index, value ->
            statement.setObject(index + 1, value)
        }
    }

    private fun map(resultSet: ResultSet, requesterUserId: Long?): ItemDto {
        val date = resultSet.getTimestamp("ItemDate")
        val createdAt = resultSet.getTimestamp("CreatedAt")
        val updatedAt = resultSet.getTimestamp("UpdatedAt")
        val publishedAt = resultSet.getTimestamp("PublishedAt")
        val deliveredAt = resultSet.getTimestamp("DeliveredAt")
        val ownerId = resultSet.getLong("OwnerId")
        val isMine = requesterUserId != null && requesterUserId == ownerId
        val showPhone = resultSet.getBoolean("ShowPhone")
        val phone = resultSet.getString("Phone")
        val visiblePhone = if (showPhone && (isMine || publicationStatusVisibleToPublic(resultSet.getString("PublicationStatus")))) phone else null
        val dateString = date?.toInstant()?.toString()
        val publicationStatus = resultSet.getString("PublicationStatus")
        val custodyStatus = resultSet.getString("Status")
        val handoverOffice = resultSet.getString("HandoverOffice")
        return ItemDto(
            id = resultSet.getString("ItemKey"),
            type = resultSet.getString("ItemType"),
            title = resultSet.getString("Title"),
            description = resultSet.getString("Description"),
            category = resultSet.getString("Category"),
            location = resultSet.getString("Location"),
            locationTags = parseTags(resultSet.getString("LocationTags")),
            date = dateString,
            foundAt = dateString,
            contactInfo = resultSet.getString("ContactInfo"),
            status = custodyStatus,
            custodyStatus = custodyStatus,
            handoverOffice = handoverOffice,
            finderName = resultSet.getString("FinderName"),
            phone = visiblePhone,
            showPhone = showPhone,
            imageUrl = resultSet.getString("ImageUrl"),
            isMine = isMine,
            createdAt = createdAt?.toInstant()?.toString() ?: Instant.now().toString(),
            updatedAt = updatedAt?.toInstant()?.toString(),
            publishedAt = publishedAt?.toInstant()?.toString(),
            publicationStatus = publicationStatus,
            ownerName = resultSet.getString("OwnerName"),
            reviewStatus = resultSet.getString("ReviewStatus"),
            rejectReason = resultSet.getString("RejectReason"),
            deliveredAt = deliveredAt?.toInstant()?.toString()
        )
    }

    private fun publicationStatusVisibleToPublic(status: String?): Boolean = status == "PUBLISHED"

    private fun parseTags(raw: String?): List<String> =
        raw?.split("|")?.map { it.trim() }?.filter { it.isNotBlank() } ?: emptyList()

    private companion object {
        const val UNION_QUERY = """
            SELECT CONCAT(N'lost-', CAST(l.LostItemId AS NVARCHAR(30))) AS ItemKey,
                   N'lost' AS ItemType, l.LostItemId AS ItemId, l.Title, l.Description, l.Category, l.Location,
                   CAST(NULL AS NVARCHAR(300)) AS LocationTags,
                   l.LostDate AS ItemDate, l.ContactInfo AS ContactInfo, l.Status, N'PUBLISHED' AS PublicationStatus,
                   CAST(NULL AS NVARCHAR(200)) AS HandoverOffice,
                    l.CreatedAt, CAST(NULL AS DATETIME2(3)) AS UpdatedAt, l.CreatedAt AS PublishedAt,
                    u.FullName AS OwnerName, l.UserId AS OwnerId,
                    l.ImageUrl, l.FinderName, l.Phone, l.ShowPhone, l.ReviewStatus, l.RejectReason, l.DeliveredAt
            FROM dbo.LostItems AS l
            INNER JOIN dbo.Users AS u ON u.UserId = l.UserId
            UNION ALL
            SELECT CONCAT(N'found-', CAST(f.FoundItemId AS NVARCHAR(30))) AS ItemKey,
                   N'found' AS ItemType, f.FoundItemId AS ItemId, f.Title, f.Description, f.Category, f.Location,
                   f.LocationTags,
                   f.FoundDate AS ItemDate, f.HandoverInfo AS ContactInfo, f.Status, ISNULL(f.PublicationStatus, N'PUBLISHED') AS PublicationStatus,
                   f.HandoverOffice,
                    f.CreatedAt, f.UpdatedAt, f.PublishedAt,
                    u.FullName AS OwnerName, f.UserId AS OwnerId,
                    f.ImageUrl, f.FinderName, f.Phone, f.ShowPhone, f.ReviewStatus, f.RejectReason, f.DeliveredAt
            FROM dbo.FoundItems AS f
            INNER JOIN dbo.Users AS u ON u.UserId = f.UserId
        """
    }
}
