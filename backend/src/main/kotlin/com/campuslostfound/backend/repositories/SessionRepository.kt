package com.campuslostfound.backend.repositories

import com.campuslostfound.backend.database.DatabaseFactory
import java.sql.Timestamp
import java.time.Instant

open class SessionRepository {
    open fun createSession(userId: Long, tokenHash: String, expiresAt: Instant): Long {
        DatabaseFactory.connection().use { connection ->
            connection.prepareStatement(
                """
                INSERT INTO dbo.AuthSessions (UserId, TokenHash, ExpiresAt, CreatedAt)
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
        throw IllegalStateException("Failed to create session")
    }

    open fun isSessionValid(tokenHash: String, now: Instant = Instant.now()): Boolean {
        DatabaseFactory.connection().use { connection ->
            connection.prepareStatement(
                """
                SELECT 1
                FROM dbo.AuthSessions
                WHERE TokenHash = ? AND RevokedAt IS NULL AND ExpiresAt > ?
                """.trimIndent()
            ).use { statement ->
                statement.setString(1, tokenHash)
                statement.setTimestamp(2, Timestamp.from(now))
                statement.executeQuery().use { rs -> return rs.next() }
            }
        }
    }

    open fun findUserIdForToken(tokenHash: String, now: Instant = Instant.now()): Long? {
        DatabaseFactory.connection().use { connection ->
            connection.prepareStatement(
                """
                SELECT TOP (1) UserId
                FROM dbo.AuthSessions
                WHERE TokenHash = ? AND RevokedAt IS NULL AND ExpiresAt > ?
                """.trimIndent()
            ).use { statement ->
                statement.setString(1, tokenHash)
                statement.setTimestamp(2, Timestamp.from(now))
                statement.executeQuery().use { rs -> return if (rs.next()) rs.getLong("UserId") else null }
            }
        }
    }

    open fun revokeSession(tokenHash: String) {
        DatabaseFactory.connection().use { connection ->
            connection.prepareStatement(
                "UPDATE dbo.AuthSessions SET RevokedAt = SYSUTCDATETIME() WHERE TokenHash = ? AND RevokedAt IS NULL"
            ).use { statement ->
                statement.setString(1, tokenHash)
                statement.executeUpdate()
            }
        }
    }

    open fun revokeAllForUser(userId: Long) {
        DatabaseFactory.connection().use { connection ->
            connection.prepareStatement(
                "UPDATE dbo.AuthSessions SET RevokedAt = SYSUTCDATETIME() WHERE UserId = ? AND RevokedAt IS NULL"
            ).use { statement ->
                statement.setLong(1, userId)
                statement.executeUpdate()
            }
        }
    }
}

