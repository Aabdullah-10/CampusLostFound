package com.campuslostfound.backend.services

import jakarta.mail.Authenticator
import jakarta.mail.Message
import jakarta.mail.PasswordAuthentication
import jakarta.mail.Session
import jakarta.mail.Transport
import jakarta.mail.internet.InternetAddress
import jakarta.mail.internet.MimeMessage
import org.slf4j.LoggerFactory
import java.util.Properties

class SmtpEmailException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)

open class SmtpEmailService(
    private val enabled: Boolean,
    private val host: String?,
    private val port: Int,
    private val username: String?,
    private val password: String?,
    private val fromEmail: String?,
    private val fromName: String,
    private val useStartTls: Boolean,
    private val useSsl: Boolean
) {
    private val log = LoggerFactory.getLogger(SmtpEmailService::class.java)

    open fun isConfigured(): Boolean =
        enabled && !host.isNullOrBlank() && !username.isNullOrBlank() && !password.isNullOrBlank() && !fromEmail.isNullOrBlank()

    open fun sendPasswordResetEmail(toEmail: String, resetUrl: String, expiresMinutes: Int) {
        if (!isConfigured()) throw SmtpEmailException("SMTP is not configured")

        val normalizedHost = host!!.trim()
        val normalizedUsername = username!!.trim()
        val normalizedPassword = password!!.filterNot { it.isWhitespace() }
        val normalizedFromEmail = fromEmail!!.trim()

        val props = Properties().apply {
            put("mail.transport.protocol", "smtp")
            put("mail.smtp.auth", "true")
            put("mail.smtp.host", normalizedHost)
            put("mail.smtp.port", port.toString())
            put("mail.smtp.connectiontimeout", "10000")
            put("mail.smtp.timeout", "10000")
            put("mail.smtp.writetimeout", "10000")
            if (useStartTls) {
                put("mail.smtp.starttls.enable", "true")
                put("mail.smtp.starttls.required", "true")
            }
            if (useSsl) {
                put("mail.smtp.ssl.enable", "true")
            }
        }

        val session = Session.getInstance(props, object : Authenticator() {
            override fun getPasswordAuthentication(): PasswordAuthentication =
                PasswordAuthentication(normalizedUsername, normalizedPassword)
        })

        val subject = "Ø¥Ø¹Ø§Ø¯Ø© ØªØ¹ÙŠÙŠÙ† ÙƒÙ„Ù…Ø© Ø§Ù„Ù…Ø±ÙˆØ± - Ù…ÙÙ‚ÙˆØ¯Ø§Øª Ø§Ù„Ù…Ø¹Ù‡Ø¯"
        val body = """
            Ù…Ø±Ø­Ø¨Ù‹Ø§ØŒ

            ØªÙ„Ù‚ÙŠÙ†Ø§ Ø·Ù„Ø¨Ù‹Ø§ Ù„Ø¥Ø¹Ø§Ø¯Ø© ØªØ¹ÙŠÙŠÙ† ÙƒÙ„Ù…Ø© Ø§Ù„Ù…Ø±ÙˆØ± Ø§Ù„Ø®Ø§ØµØ© Ø¨Ø­Ø³Ø§Ø¨Ùƒ ÙÙŠ ØªØ·Ø¨ÙŠÙ‚ Ù…ÙÙ‚ÙˆØ¯Ø§Øª Ø§Ù„Ù…Ø¹Ù‡Ø¯.

            Ù„Ø¥Ø¹Ø§Ø¯Ø© ØªØ¹ÙŠÙŠÙ† ÙƒÙ„Ù…Ø© Ø§Ù„Ù…Ø±ÙˆØ±ØŒ Ø§Ø¶ØºØ· Ø¹Ù„Ù‰ Ø§Ù„Ø±Ø§Ø¨Ø· Ø§Ù„ØªØ§Ù„ÙŠ:
            $resetUrl

            Ù‡Ø°Ø§ Ø§Ù„Ø±Ø§Ø¨Ø· ØµØ§Ù„Ø­ Ù„Ù…Ø¯Ø© $expiresMinutes Ø¯Ù‚ÙŠÙ‚Ø© ÙˆÙŠÙ…ÙƒÙ† Ø§Ø³ØªØ®Ø¯Ø§Ù…Ù‡ Ù…Ø±Ø© ÙˆØ§Ø­Ø¯Ø© ÙÙ‚Ø·.

            Ø¥Ø°Ø§ Ù„Ù… ØªØ·Ù„Ø¨ Ø¥Ø¹Ø§Ø¯Ø© ØªØ¹ÙŠÙŠÙ† ÙƒÙ„Ù…Ø© Ø§Ù„Ù…Ø±ÙˆØ±ØŒ ÙŠÙ…ÙƒÙ†Ùƒ ØªØ¬Ø§Ù‡Ù„ Ù‡Ø°Ù‡ Ø§Ù„Ø±Ø³Ø§Ù„Ø© ÙˆÙ„Ù† ÙŠØªÙ… ØªØºÙŠÙŠØ± ÙƒÙ„Ù…Ø© Ø§Ù„Ù…Ø±ÙˆØ± Ø§Ù„Ø®Ø§ØµØ© Ø¨Ùƒ.

            Ù…Ø¹ ØªØ­ÙŠØ§Øª
            ÙØ±ÙŠÙ‚ Ù…ÙÙ‚ÙˆØ¯Ø§Øª Ø§Ù„Ù…Ø¹Ù‡Ø¯
        """.trimIndent()

        log.info(
            "SMTP send starting host={} port={} startTls={} ssl={} from={}",
            normalizedHost,
            port,
            useStartTls,
            useSsl,
            normalizedFromEmail
        )
        try {
            val message = MimeMessage(session).apply {
                setFrom(InternetAddress(normalizedFromEmail, fromName, Charsets.UTF_8.name()))
                setRecipients(Message.RecipientType.TO, InternetAddress.parse(toEmail, false))
                setSubject(subject, Charsets.UTF_8.name())
                setText(body, Charsets.UTF_8.name())
            }
            Transport.send(message)
            log.info("SMTP send accepted by server for recipientDomain={}", toEmail.substringAfter('@', "unknown"))
        } catch (e: Exception) {
            throw SmtpEmailException("Failed to send password reset email", e)
        }
    }
}

