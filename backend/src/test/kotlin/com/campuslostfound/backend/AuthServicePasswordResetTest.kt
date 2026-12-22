package com.campuslostfound.backend

import com.campuslostfound.backend.models.ForgotPasswordRequest
import com.campuslostfound.backend.models.ResetPasswordRequest
import com.campuslostfound.backend.models.UserDto
import com.campuslostfound.backend.repositories.PasswordResetTokenRecord
import com.campuslostfound.backend.repositories.PasswordResetTokenRepository
import com.campuslostfound.backend.repositories.SessionRepository
import com.campuslostfound.backend.repositories.UserRepository
import com.campuslostfound.backend.services.AuthService
import com.campuslostfound.backend.services.PasswordResetDeliveryException
import com.campuslostfound.backend.services.ResetTokenException
import com.campuslostfound.backend.services.SessionService
import com.campuslostfound.backend.services.SmtpEmailService
import com.campuslostfound.backend.services.ValidationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import java.time.Instant

class AuthServicePasswordResetTest {

    @Test
    fun `forgot password creates hashed token and sends reset link for existing user`() {
        val userRepo = FakeUserRepository().apply {
            putUser(1L, "Student", "student@mcit.edu.eg", "01012345678", "old-hash")
        }
        val tokenRepo = FakePasswordResetTokenRepository()
        val email = FakeSmtpEmailService(configured = true)
        val service = service(userRepo, tokenRepo, email)

        service.requestPasswordReset(ForgotPasswordRequest(email = "student@mcit.edu.eg"))

        assertEquals(1, tokenRepo.created.size)
        val created = tokenRepo.created.single()
        assertEquals(1L, created.userId)
        assertEquals(64, created.tokenHash.length)
        assertNotEquals(email.lastResetToken, created.tokenHash)
        assertTrue(created.expiresAt.isAfter(Instant.now()))
        assertEquals("student@mcit.edu.eg", email.lastToEmail)
        assertTrue(email.lastResetUrl!!.startsWith("https://example.com/reset-password?token="))
        assertTrue(email.lastResetUrl!!.contains(email.lastResetToken!!))
        assertEquals(15, email.lastExpiresMinutes)
    }

    @Test
    fun `forgot password is silent for unknown email but still requires smtp config`() {
        val userRepo = FakeUserRepository()
        val tokenRepo = FakePasswordResetTokenRepository()
        val email = FakeSmtpEmailService(configured = true)
        val service = service(userRepo, tokenRepo, email)

        service.requestPasswordReset(ForgotPasswordRequest(email = "missing@mcit.edu.eg"))

        assertTrue(tokenRepo.created.isEmpty())
        assertNull(email.lastResetUrl)
    }

    @Test
    fun `forgot password rejects invalid email format`() {
        val service = service(FakeUserRepository(), FakePasswordResetTokenRepository(), FakeSmtpEmailService(configured = true))
        val ex = assertFailsWith<ValidationException> {
            service.requestPasswordReset(ForgotPasswordRequest(email = "bad-email"))
        }
        assertEquals("email", ex.errors.keys.single())
    }

    @Test
    fun `forgot password fails when smtp not configured`() {
        val userRepo = FakeUserRepository().apply { putUser(1L, "S", "s@mcit.edu.eg", "01012345678", "h") }
        val service = service(userRepo, FakePasswordResetTokenRepository(), FakeSmtpEmailService(configured = false))
        assertFailsWith<PasswordResetDeliveryException> {
            service.requestPasswordReset(ForgotPasswordRequest(email = "s@mcit.edu.eg"))
        }
    }

    @Test
    fun `reset password updates hash marks token used and revokes sessions`() {
        val userRepo = FakeUserRepository().apply { putUser(7L, "Student", "student@mcit.edu.eg", "01012345678", "old-hash") }
        val tokenRepo = FakePasswordResetTokenRepository()
        val email = FakeSmtpEmailService(configured = true)
        val sessionRepo = FakeSessionRepository()
        val sessionService = SessionService(sessionRepo)
        val service = AuthService(userRepo, sessionService, tokenRepo, email, "https://example.com/reset-password", 15)

        service.requestPasswordReset(ForgotPasswordRequest(email = "student@mcit.edu.eg"))
        val token = email.lastResetToken!!
        val oldHash = userRepo.passwordHashByUserId[7L]
        sessionRepo.activeUserIds += 7L

        service.resetPassword(ResetPasswordRequest(token = token, newPassword = "NewPass123", confirmPassword = "NewPass123"))

        val newHash = userRepo.passwordHashByUserId[7L]
        assertNotNull(newHash)
        assertNotEquals(oldHash, newHash)
        assertTrue(org.mindrot.jbcrypt.BCrypt.checkpw("NewPass123", newHash))
        assertFalse(org.mindrot.jbcrypt.BCrypt.checkpw("OldPass123", newHash))
        assertTrue(tokenRepo.usedTokenIds.contains(tokenRepo.created.single().tokenId))
        assertTrue(tokenRepo.revokedAllForUser.contains(7L))
        assertFalse(sessionRepo.activeUserIds.contains(7L))
    }

    @Test
    fun `reset password rejects invalid token mismatched and weak password`() {
        val userRepo = FakeUserRepository().apply { putUser(1L, "S", "s@mcit.edu.eg", "01012345678", "old") }
        val tokenRepo = FakePasswordResetTokenRepository()
        val email = FakeSmtpEmailService(configured = true)
        val service = service(userRepo, tokenRepo, email)
        service.requestPasswordReset(ForgotPasswordRequest(email = "s@mcit.edu.eg"))
        val token = email.lastResetToken!!

        val weak = assertFailsWith<ValidationException> {
            service.resetPassword(ResetPasswordRequest(token = token, newPassword = "short", confirmPassword = "short"))
        }
        assertTrue(weak.errors.containsKey("newPassword"))

        val mismatch = assertFailsWith<ValidationException> {
            service.resetPassword(ResetPasswordRequest(token = token, newPassword = "NewPass123", confirmPassword = "Different123"))
        }
        assertTrue(mismatch.errors.containsKey("confirmPassword"))

        assertFailsWith<ResetTokenException> {
            service.resetPassword(ResetPasswordRequest(token = "wrong-token", newPassword = "NewPass123", confirmPassword = "NewPass123"))
        }
    }

    @Test
    fun `reset password cannot reuse same token`() {
        val userRepo = FakeUserRepository().apply { putUser(3L, "S", "s3@mcit.edu.eg", "01012345670", "old") }
        val tokenRepo = FakePasswordResetTokenRepository()
        val email = FakeSmtpEmailService(configured = true)
        val service = service(userRepo, tokenRepo, email)
        service.requestPasswordReset(ForgotPasswordRequest(email = "s3@mcit.edu.eg"))
        val token = email.lastResetToken!!

        service.resetPassword(ResetPasswordRequest(token, "NewPass123", "NewPass123"))
        val ex = assertFailsWith<ResetTokenException> {
            service.resetPassword(ResetPasswordRequest(token, "Another123", "Another123"))
        }
        assertEquals("INVALID_OR_EXPIRED", ex.code)
    }

    @Test
    fun `expired token is rejected`() {
        val userRepo = FakeUserRepository().apply { putUser(4L, "S", "s4@mcit.edu.eg", "01012345671", "old") }
        val tokenRepo = FakePasswordResetTokenRepository().apply { forceExpired = true }
        val email = FakeSmtpEmailService(configured = true)
        val service = service(userRepo, tokenRepo, email)
        service.requestPasswordReset(ForgotPasswordRequest(email = "s4@mcit.edu.eg"))

        val ex = assertFailsWith<ResetTokenException> {
            service.resetPassword(ResetPasswordRequest(email.lastResetToken!!, "NewPass123", "NewPass123"))
        }
        assertEquals("INVALID_OR_EXPIRED", ex.code)
    }

    private fun service(
        userRepo: FakeUserRepository,
        tokenRepo: FakePasswordResetTokenRepository,
        email: FakeSmtpEmailService,
        sessionRepo: FakeSessionRepository = FakeSessionRepository()
    ): AuthService {
        return AuthService(
            userRepository = userRepo,
            sessionService = SessionService(sessionRepo),
            passwordResetTokenRepository = tokenRepo,
            emailService = email,
            resetBaseUrl = "https://example.com/reset-password",
            resetTokenTtlMinutes = 15
        )
    }

    private class FakeSmtpEmailService(configured: Boolean) : SmtpEmailService(configured, "smtp", 587, "u", "p", "noreply@example.com", "Test", true, false) {
        private val configuredFlag = configured
        var lastToEmail: String? = null
        var lastResetUrl: String? = null
        var lastResetToken: String? = null
        var lastExpiresMinutes: Int? = null
        override fun isConfigured(): Boolean = configuredFlag
        override fun sendPasswordResetEmail(toEmail: String, resetUrl: String, expiresMinutes: Int) {
            lastToEmail = toEmail
            lastResetUrl = resetUrl
            lastResetToken = resetUrl.substringAfter("token=", "")
            lastExpiresMinutes = expiresMinutes
        }
    }

    private class FakeUserRepository : UserRepository() {
        private val usersByEmail = mutableMapOf<String, UserDto>()
        val passwordHashByUserId = mutableMapOf<Long, String>()
        private var nextId = 100L

        fun putUser(id: Long, name: String, email: String, phone: String, hash: String) {
            val dto = UserDto(id, name, email, phone, Instant.now().toString())
            usersByEmail[email] = dto
            passwordHashByUserId[id] = hash
        }

        override fun findByEmail(email: String): UserDto? = usersByEmail[email]
        override fun updatePasswordHash(userId: Long, passwordHash: String) { passwordHashByUserId[userId] = passwordHash }
        override fun emailExists(email: String): Boolean = usersByEmail.containsKey(email)
        override fun phoneExists(phoneNumber: String): Boolean = usersByEmail.values.any { it.phoneNumber == phoneNumber }
        override fun findById(id: Long): UserDto? = usersByEmail.values.firstOrNull { it.userId == id }
        override fun createUser(fullName: String, email: String, phoneNumber: String, passwordHash: String, role: String): UserDto {
            val id = nextId++
            val dto = UserDto(id, fullName, email, phoneNumber, Instant.now().toString(), role)
            usersByEmail[email] = dto
            passwordHashByUserId[id] = passwordHash
            return dto
        }
        override fun findForLogin(identifier: String, normalizedPhone: String?): com.campuslostfound.backend.models.UserAuthRecord? {
            val user = usersByEmail[identifier] ?: usersByEmail.values.firstOrNull { it.phoneNumber == identifier || it.phoneNumber == normalizedPhone }
                ?: return null
            val hash = passwordHashByUserId[user.userId] ?: return null
            return com.campuslostfound.backend.models.UserAuthRecord(user, hash)
        }
    }

    private data class CreatedToken(val tokenId: Long, val userId: Long, val tokenHash: String, val expiresAt: Instant)
    private class FakePasswordResetTokenRepository : PasswordResetTokenRepository() {
        val created = mutableListOf<CreatedToken>()
        val usedTokenIds = mutableSetOf<Long>()
        val revokedAllForUser = mutableSetOf<Long>()
        var forceExpired: Boolean = false
        private var seq = 1L
        private val records = mutableMapOf<Long, PasswordResetTokenRecord>()

        override fun create(userId: Long, tokenHash: String, expiresAt: Instant): Long {
            val id = seq++
            val actualExpiry = if (forceExpired) Instant.now().minusSeconds(60) else expiresAt
            created += CreatedToken(id, userId, tokenHash, actualExpiry)
            records[id] = PasswordResetTokenRecord(id, userId, tokenHash, actualExpiry, null, null)
            return id
        }

        override fun findActiveByHash(tokenHash: String, now: Instant): PasswordResetTokenRecord? {
            return records.values.firstOrNull { it.tokenHash == tokenHash }
        }

        override fun markUsed(tokenId: Long, now: Instant): Boolean {
            val rec = records[tokenId] ?: return false
            if (rec.usedAt != null || rec.revokedAt != null || !rec.expiresAt.isAfter(now)) return false
            records[tokenId] = rec.copy(usedAt = now)
            usedTokenIds += tokenId
            return true
        }

        override fun revokeActiveForUser(userId: Long, exceptTokenId: Long?) {
            revokedAllForUser += userId
            val now = Instant.now()
            records.filter { it.value.userId == userId && it.value.usedAt == null && it.value.revokedAt == null && (exceptTokenId == null || it.key != exceptTokenId) }
                .forEach { (id, rec) -> records[id] = rec.copy(revokedAt = now) }
        }
    }

    private class FakeSessionRepository : SessionRepository() {
        val activeUserIds = mutableSetOf<Long>()
        override fun revokeAllForUser(userId: Long) { activeUserIds.remove(userId) }
        override fun createSession(userId: Long, tokenHash: String, expiresAt: Instant): Long { activeUserIds += userId; return 1L }
        override fun isSessionValid(tokenHash: String, now: Instant): Boolean = true
        override fun findUserIdForToken(tokenHash: String, now: Instant): Long? = null
        override fun revokeSession(tokenHash: String) {}
    }
}
