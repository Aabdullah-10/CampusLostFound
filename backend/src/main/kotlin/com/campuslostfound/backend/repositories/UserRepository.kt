package com.campuslostfound.backend.repositories

import com.campuslostfound.backend.database.DatabaseFactory
import com.campuslostfound.backend.models.UserAuthRecord
import com.campuslostfound.backend.models.UserDto
import java.sql.Statement
import java.sql.Timestamp
import java.time.Instant

open class UserRepository {
    open fun emailExists(email: String): Boolean {
        DatabaseFactory.connection().use { connection ->
            connection.prepareStatement("SELECT 1 FROM dbo.Users WHERE Email = ?").use { statement ->
                statement.setString(1, email)
                statement.executeQuery().use { resultSet ->
                    return resultSet.next()
                }
            }
        }
    }

    open fun phoneExists(phoneNumber: String): Boolean {
        DatabaseFactory.connection().use { connection ->
            connection.prepareStatement("SELECT 1 FROM dbo.Users WHERE PhoneNumber = ?").use { statement ->
                statement.setString(1, phoneNumber)
                statement.executeQuery().use { resultSet ->
                    return resultSet.next()
                }
            }
        }
    }

    open fun createUser(fullName: String, email: String, phoneNumber: String, passwordHash: String, role: String = "student"): UserDto {
        DatabaseFactory.connection().use { connection ->
            connection.prepareStatement(
                """
                INSERT INTO dbo.Users (FullName, Email, PhoneNumber, PasswordHash, Role, CreatedAt)
                VALUES (?, ?, ?, ?, ?, SYSUTCDATETIME());
                """.trimIndent(),
                Statement.RETURN_GENERATED_KEYS
            ).use { statement ->
                statement.setString(1, fullName)
                statement.setString(2, email)
                statement.setString(3, phoneNumber)
                statement.setString(4, passwordHash)
                statement.setString(5, role)
                statement.executeUpdate()
                statement.generatedKeys.use { keys ->
                    if (keys.next()) {
                        val id = keys.getLong(1)
                        return findById(id) ?: UserDto(id, fullName, email, phoneNumber, Instant.now().toString(), role)
                    }
                }
            }
        }
        throw IllegalStateException("Failed to create user")
    }

    open fun findForLogin(identifier: String, normalizedPhone: String?): UserAuthRecord? {
        DatabaseFactory.connection().use { connection ->
            connection.prepareStatement(
                """
                SELECT TOP (1) UserId, FullName, Email, PhoneNumber, PasswordHash, CreatedAt, ISNULL(Role,N'student') AS Role
                FROM dbo.Users
                WHERE Email = ? OR PhoneNumber = ? OR PhoneNumber = ?
                """.trimIndent()
            ).use { statement ->
                statement.setString(1, identifier)
                statement.setString(2, identifier)
                statement.setString(3, normalizedPhone ?: "")
                statement.executeQuery().use { resultSet ->
                    if (resultSet.next()) {
                        val createdAt = resultSet.getTimestamp("CreatedAt")
                        return UserAuthRecord(
                            user = UserDto(
                                userId = resultSet.getLong("UserId"),
                                fullName = resultSet.getString("FullName"),
                                email = resultSet.getString("Email"),
                                 phoneNumber = resultSet.getString("PhoneNumber"),
                                 createdAt = createdAt?.toInstant()?.toString() ?: "",
                                 role = resultSet.getString("Role") ?: "student"
                             ),
                            passwordHash = resultSet.getString("PasswordHash")
                        )
                    }
                }
            }
        }
        return null
    }

    open fun findById(id: Long): UserDto? {
        DatabaseFactory.connection().use { connection ->
            connection.prepareStatement(
                "SELECT UserId, FullName, Email, PhoneNumber, CreatedAt, ISNULL(Role,N'student') AS Role FROM dbo.Users WHERE UserId = ?"
            ).use { statement ->
                statement.setLong(1, id)
                statement.executeQuery().use { resultSet ->
                    if (resultSet.next()) {
                        val createdAt = resultSet.getTimestamp("CreatedAt")
                        return UserDto(
                            userId = resultSet.getLong("UserId"),
                            fullName = resultSet.getString("FullName"),
                            email = resultSet.getString("Email"),
                            phoneNumber = resultSet.getString("PhoneNumber"),
                            createdAt = createdAt?.toInstant()?.toString() ?: "",
                            role = resultSet.getString("Role") ?: "student"
                        )
                    }
                }
            }
        }
        return null
    }

    open fun findByEmail(email: String): UserDto? {
        DatabaseFactory.connection().use { connection ->
            connection.prepareStatement(
                "SELECT TOP (1) UserId, FullName, Email, PhoneNumber, CreatedAt, ISNULL(Role,N'student') AS Role FROM dbo.Users WHERE Email = ?"
            ).use { statement ->
                statement.setString(1, email)
                statement.executeQuery().use { resultSet ->
                    if (resultSet.next()) {
                        val createdAt = resultSet.getTimestamp("CreatedAt")
                        return UserDto(
                            userId = resultSet.getLong("UserId"),
                            fullName = resultSet.getString("FullName"),
                            email = resultSet.getString("Email"),
                            phoneNumber = resultSet.getString("PhoneNumber"),
                            createdAt = createdAt?.toInstant()?.toString() ?: "",
                            role = resultSet.getString("Role") ?: "student"
                        )
                    }
                }
            }
        }
        return null
    }

    open fun updatePasswordHash(userId: Long, passwordHash: String) {
        DatabaseFactory.connection().use { connection ->
            connection.prepareStatement("UPDATE dbo.Users SET PasswordHash = ? WHERE UserId = ?").use { statement ->
                statement.setString(1, passwordHash)
                statement.setLong(2, userId)
                statement.executeUpdate()
            }
        }
    }
}
