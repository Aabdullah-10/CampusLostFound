package com.campuslostfound.backend.repositories

import com.campuslostfound.backend.database.DatabaseFactory
import java.sql.Timestamp
import java.time.Instant

data class PasswordResetTokenRecord(
    val tokenId: Long,
    val userId: Long,
    val tokenHash: String,
    val expiresAt: Instant,
    val usedAt: Instant?,
    val revokedAt: Instant?
)

open class PasswordResetTokenRepository {
    open fun create(userId: Long, tokenHash: String, expiresAt: Instant): Long {
        DatabaseFactory.connection().use { connection ->
            connection.prepareStatement(
                """
                INSERT INTO dbo.PasswordResetTokens (UserId, TokenHash, ExpiresAt, CreatedAt)
                VALUES (?, ?, ?, SYSUTCDATETIME());
                """.trimIndent(),
                java.sql.Statement.RETURN_GENERATED_KEYS
            ).use { statement ->
                statement.setLong(1, userId)
                statement.setString(2, tokenHash)
                statement.setTimestamp(3, Timestamp.from(expiresAt))
                statement.executeUpdate()
                statement.generatedKeys.use { keys ->
                    if (keys.next()) return keys.getLong(1)
                }
            }
        }
        throw IllegalStateException("Failed to create password reset token")
    }

    open fun findActiveByHash(tokenHash: String, now: Instant): PasswordResetTokenRecord? {
        DatabaseFactory.connection().use { connection ->
            connection.prepareStatement(
                """
                SELECT TOP (1) TokenId, UserId, TokenHash, ExpiresAt, UsedAt, RevokedAt
                FROM dbo.PasswordResetTokens
                WHERE TokenHash = ?
                """.trimIndent()
            ).use { statement ->
                statement.setString(1, tokenHash)
                statement.executeQuery().use { rs ->
                    if (rs.next()) {
                        return PasswordResetTokenRecord(
                            tokenId = rs.getLong("TokenId"),
                            userId = rs.getLong("UserId"),
                            tokenHash = rs.getString("TokenHash"),
                            expiresAt = rs.getTimestamp("ExpiresAt").toInstant(),
                            usedAt = rs.getTimestamp("UsedAt")?.toInstant(),
                            revokedAt = rs.getTimestamp("RevokedAt")?.toInstant()
                        )
                    }
                }
            }
        }
        return null
    }

    open fun markUsed(tokenId: Long, now: Instant = Instant.now()): Boolean {
        DatabaseFactory.connection().use { connection ->
            connection.prepareStatement(
                """
                UPDATE dbo.PasswordResetTokens
                SET UsedAt = ?
                WHERE TokenId = ? AND UsedAt IS NULL AND RevokedAt IS NULL AND ExpiresAt > ?
                """.trimIndent()
            ).use { statement ->
                statement.setTimestamp(1, Timestamp.from(now))
                statement.setLong(2, tokenId)
                statement.setTimestamp(3, Timestamp.from(now))
                return statement.executeUpdate() == 1
            }
        }
    }

    open fun revokeActiveForUser(userId: Long, exceptTokenId: Long? = null) {
        DatabaseFactory.connection().use { connection ->
            val sql = if (exceptTokenId == null) {
                """
                UPDATE dbo.PasswordResetTokens
                SET RevokedAt = SYSUTCDATETIME()
                WHERE UserId = ? AND UsedAt IS NULL AND RevokedAt IS NULL
                """.trimIndent()
            } else {
                """
                UPDATE dbo.PasswordResetTokens
                SET RevokedAt = SYSUTCDATETIME()
                WHERE UserId = ? AND UsedAt IS NULL AND RevokedAt IS NULL AND TokenId <> ?
                """.trimIndent()
            }
            connection.prepareStatement(sql).use { statement ->
                statement.setLong(1, userId)
                if (exceptTokenId != null) statement.setLong(2, exceptTokenId)
                statement.executeUpdate()
            }
        }
    }
}

