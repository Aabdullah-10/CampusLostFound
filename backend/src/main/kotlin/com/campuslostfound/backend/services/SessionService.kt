package com.campuslostfound.backend.services

import com.campuslostfound.backend.models.AuthResponse
import com.campuslostfound.backend.models.UserDto
import com.campuslostfound.backend.repositories.SessionRepository
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.Base64

open class SessionService(private val sessionRepository: SessionRepository) {
    private val secureRandom = SecureRandom()

    fun createSession(user: UserDto): AuthResponse {
        val token = generateToken()
        val tokenHash = hashToken(token)
        val expiresAt = Instant.now().plus(TOKEN_TTL_DAYS, ChronoUnit.DAYS)
        sessionRepository.createSession(user.userId, tokenHash, expiresAt)
        return AuthResponse(token = token, expiresAt = expiresAt.toString(), user = user)
    }

    open fun isTokenValid(token: String): Boolean {
        val normalized = token.trim()
        if (normalized.isBlank()) return false
        return sessionRepository.isSessionValid(hashToken(normalized), Instant.now())
    }

    open fun userIdForToken(token: String): Long? {
        val normalized = token.trim()
        if (normalized.isBlank()) return null
        return sessionRepository.findUserIdForToken(hashToken(normalized))
    }

    fun revokeToken(token: String) {
        val normalized = token.trim()
        if (normalized.isBlank()) return
        sessionRepository.revokeSession(hashToken(normalized))
    }

    fun revokeAllForUser(userId: Long) {
        sessionRepository.revokeAllForUser(userId)
    }

    private fun generateToken(): String {
        val bytes = ByteArray(32)
        secureRandom.nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    private fun hashToken(token: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(token.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val TOKEN_TTL_DAYS: Long = 30
    }
}
