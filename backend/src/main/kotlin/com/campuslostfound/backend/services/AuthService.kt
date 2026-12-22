package com.campuslostfound.backend.services

import com.campuslostfound.backend.models.AuthResponse
import com.campuslostfound.backend.models.ForgotPasswordRequest
import com.campuslostfound.backend.models.LoginRequest
import com.campuslostfound.backend.models.RegisterRequest
import com.campuslostfound.backend.models.ResetPasswordRequest
import com.campuslostfound.backend.models.UserDto
import com.campuslostfound.backend.repositories.PasswordResetTokenRepository
import com.campuslostfound.backend.repositories.UserRepository
import org.mindrot.jbcrypt.BCrypt
import org.slf4j.LoggerFactory
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.Base64

class ValidationException(val errors: Map<String, String>) : RuntimeException("Validation failed")
class ConflictException(val messageText: String, val field: String) : RuntimeException(messageText)
class InvalidCredentialsException(messageText: String = "?????? ?????? ??? ?????") : RuntimeException(messageText)
class ResetTokenException(val code: String, message: String) : RuntimeException(message)
class PasswordResetDeliveryException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)

class AuthService(
    private val userRepository: UserRepository,
    private val sessionService: SessionService,
    private val passwordResetTokenRepository: PasswordResetTokenRepository,
    private val emailService: SmtpEmailService,
    private val resetBaseUrl: String,
    private val resetTokenTtlMinutes: Long = 15
) {
    private val secureRandom = SecureRandom()
    private val log = LoggerFactory.getLogger(AuthService::class.java)

    fun register(request: RegisterRequest): AuthResponse {
        val fullNameRaw = request.fullName.trim()
        val email = request.email.trim().lowercase()
        val phoneNumber = normalizeEgyptianPhone(request.phoneNumber.trim())
        val password = request.password

        val errors = mutableMapOf<String, String>()

        if (fullNameRaw.isBlank()) {
            errors["fullName"] = "???? ????? ????? ??????"
        } else if (fullNameRaw.length < 3) {
            errors["fullName"] = "???? ????? ????? ?????? ???? ????"
        }

        if (email.isBlank()) {
            errors["email"] = "???? ????? ?????? ??????????"
        } else if (!isValidEmail(email)) {
            errors["email"] = "???? ????? ???? ???????? ????"
        }

        if (request.phoneNumber.trim().isBlank()) {
            errors["phoneNumber"] = "???? ????? ??? ??????"
        } else if (phoneNumber == null) {
            errors["phoneNumber"] = "???? ????? ??? ???? ???? ????"
        }

        validatePassword(password, "password", errors)

        if (errors.isNotEmpty()) {
            throw ValidationException(errors)
        }

        val normalizedPhone = phoneNumber!!
        val resolved = resolveRegistrationIdentity(fullNameRaw, errors)
        if (errors.isNotEmpty()) {
            throw ValidationException(errors)
        }
        val (fullName, role) = resolved

        if (userRepository.emailExists(email)) {
            throw ConflictException("?????? ?????????? ???? ??????", "email")
        }
        if (userRepository.phoneExists(normalizedPhone)) {
            throw ConflictException("??? ?????? ???? ??????", "phoneNumber")
        }

        val passwordHash = BCrypt.hashpw(password, BCrypt.gensalt())
        val user = userRepository.createUser(fullName, email, normalizedPhone, passwordHash, role)
        return sessionService.createSession(user)
    }

    private fun resolveRegistrationIdentity(fullNameRaw: String, errors: MutableMap<String, String>): Pair<String, String> {
        val adminCode = System.getenv("ADMIN_CODE")?.trim().orEmpty()
        if (adminCode.isEmpty()) {
            return fullNameRaw to "student"
        }
        val marker = "#$adminCode"
        if (fullNameRaw.endsWith(marker)) {
            val cleanName = fullNameRaw.removeSuffix(marker).trimEnd()
            if (cleanName.isNotBlank()) {
                return cleanName to "admin"
            }
        }
        return fullNameRaw to "student"
    }

    fun login(request: LoginRequest): AuthResponse {
        val identifier = request.identifier.trim().lowercase()
        val password = request.password
        val normalizedPhone = normalizeEgyptianPhone(identifier)

        val errors = mutableMapOf<String, String>()
        if (identifier.isBlank()) {
            errors["identifier"] = "???? ????? ?????? ?????????? ?? ??? ??????"
        } else if (!isValidEmail(identifier) && normalizedPhone == null) {
            errors["identifier"] = "???? ????? ???? ???????? ?? ??? ???? ???? ????"
        }
        if (password.isBlank()) {
            errors["password"] = "???? ????? ???? ??????"
        }
        if (errors.isNotEmpty()) {
            throw ValidationException(errors)
        }

        val record = userRepository.findForLogin(identifier, normalizedPhone)
            ?: throw InvalidCredentialsException()
        if (!BCrypt.checkpw(password, record.passwordHash)) {
            throw InvalidCredentialsException()
        }
        return sessionService.createSession(record.user)
    }

    fun requestPasswordReset(request: ForgotPasswordRequest) {
        val email = request.email.trim().lowercase()
        val errors = mutableMapOf<String, String>()
        if (email.isBlank()) {
            errors["email"] = "???? ????? ?????? ??????????"
        } else if (!isValidEmail(email)) {
            errors["email"] = "???? ????? ???? ???????? ????"
        }
        if (errors.isNotEmpty()) throw ValidationException(errors)

        if (!emailService.isConfigured()) {
            log.error("Password reset requested but SMTP is not configured")
            throw PasswordResetDeliveryException("SMTP is not configured")
        }
        val normalizedBase = resetBaseUrl.trim()
        if (normalizedBase.isBlank()) {
            log.error("Password reset requested but reset base URL is blank")
            throw PasswordResetDeliveryException("Reset base URL is not configured")
        }

        val user = userRepository.findByEmail(email)
        if (user == null) {
            log.info("Password reset requested for an email address with no matching account")
            return
        }

        val token = generateToken()
        val tokenHash = hashToken(token)
        val expiresAt = Instant.now().plus(resetTokenTtlMinutes, ChronoUnit.MINUTES)
        val tokenId = passwordResetTokenRepository.create(user.userId, tokenHash, expiresAt)
        passwordResetTokenRepository.revokeActiveForUser(user.userId, exceptTokenId = tokenId)

        val link = buildResetLink(normalizedBase, token)
        try {
            emailService.sendPasswordResetEmail(user.email, link, resetTokenTtlMinutes.toInt())
            log.info("Password reset email processed for userId={}", user.userId)
        } catch (e: Exception) {
            passwordResetTokenRepository.revokeActiveForUser(user.userId)
            val causeChain = mutableListOf<String>()
            val visitedCauses = mutableSetOf<Throwable>()
            var rootCause: Throwable? = null
            var currentCause: Throwable? = e.cause
            while (currentCause != null && visitedCauses.add(currentCause) && causeChain.size < 10) {
                rootCause = currentCause
                val message = currentCause.message?.takeIf { it.isNotBlank() } ?: "(no message)"
                causeChain += "${currentCause.javaClass.name}: $message"
                currentCause = currentCause.cause
            }
            log.error(
                "Failed to send password reset email for userId={} exceptionType={} rootCauseType={} rootCauseMessage={} causeChain={}",
                user.userId,
                e.javaClass.name,
                rootCause?.javaClass?.name ?: "none",
                rootCause?.message?.takeIf { it.isNotBlank() } ?: "(none)",
                causeChain.joinToString(" -> ").ifBlank { "(none)" }
            )
            throw PasswordResetDeliveryException("Failed to send password reset email", e)
        }
    }

    fun resetPassword(request: ResetPasswordRequest) {
        val token = request.token.trim()
        val newPassword = request.newPassword
        val confirmPassword = request.confirmPassword
        val errors = mutableMapOf<String, String>()

        if (token.isBlank()) errors["token"] = "???? ??????? ??? ???? ?? ??????"
        validatePassword(newPassword, "newPassword", errors)
        if (confirmPassword != null) {
            if (confirmPassword.isBlank()) errors["confirmPassword"] = "???? ????? ????? ??????"
            else if (newPassword != confirmPassword) errors["confirmPassword"] = "????? ?????? ??? ???????"
        }
        if (errors.isNotEmpty()) throw ValidationException(errors)

        val now = Instant.now()
        val record = passwordResetTokenRepository.findActiveByHash(hashToken(token), now)
            ?: throw ResetTokenException("INVALID_OR_EXPIRED", "???? ??????? ??? ???? ?? ??????")

        if (record.usedAt != null || record.revokedAt != null || !record.expiresAt.isAfter(now)) {
            throw ResetTokenException("INVALID_OR_EXPIRED", "???? ??????? ??? ???? ?? ??????")
        }

        val passwordHash = BCrypt.hashpw(newPassword, BCrypt.gensalt())
        val marked = passwordResetTokenRepository.markUsed(record.tokenId, now)
        if (!marked) {
            throw ResetTokenException("INVALID_OR_EXPIRED", "???? ??????? ??? ???? ?? ??????")
        }

        userRepository.updatePasswordHash(record.userId, passwordHash)
        passwordResetTokenRepository.revokeActiveForUser(record.userId)
        sessionService.revokeAllForUser(record.userId)
    }

    private fun validatePassword(password: String, field: String, errors: MutableMap<String, String>) {
        if (password.isBlank()) {
            errors[field] = "???? ????? ???? ??????"
        } else if (password.length < 8) {
            errors[field] = "???? ?????? ??? ?? ????? ??? 8 ????? ??? ?????"
        }
    }

    private fun isValidEmail(email: String): Boolean {
        val emailRegex = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
        return emailRegex.matches(email)
    }

    private fun normalizeEgyptianPhone(input: String): String? {
        val digits = input.filter { it.isDigit() }
        val normalized = when {
            digits.startsWith("00201") && digits.length == 14 -> "0" + digits.substring(2)
            digits.startsWith("201") && digits.length == 12 -> "0" + digits.substring(2)
            digits.startsWith("01") && digits.length == 11 -> digits
            else -> return null
        }
        val validPrefixes = listOf("010", "011", "012", "015")
        return if (validPrefixes.any { normalized.startsWith(it) }) normalized else null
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

    private fun buildResetLink(base: String, token: String): String {
        val separator = if (base.contains("?")) "&" else "?"
        return "$base${separator}token=${java.net.URLEncoder.encode(token, Charsets.UTF_8)}"
    }
}
