package com.campuslostfound.backend

import com.campuslostfound.backend.database.DatabaseFactory
import com.campuslostfound.backend.database.DatabaseSchema
import com.campuslostfound.backend.plugins.configureRouting
import com.campuslostfound.backend.plugins.configureSerialization
import com.campuslostfound.backend.repositories.AdminRepository
import com.campuslostfound.backend.repositories.ItemRepository
import com.campuslostfound.backend.repositories.PasswordResetTokenRepository
import com.campuslostfound.backend.repositories.SessionRepository
import com.campuslostfound.backend.repositories.UserRepository
import com.campuslostfound.backend.services.AdminService
import com.campuslostfound.backend.services.AuthService
import com.campuslostfound.backend.services.ImageStorageService
import com.campuslostfound.backend.services.ItemService
import com.campuslostfound.backend.services.SessionService
import com.campuslostfound.backend.services.SmtpEmailService
import io.ktor.server.application.*
import io.ktor.server.netty.EngineMain
import org.slf4j.LoggerFactory

fun main(args: Array<String>) {
    EngineMain.main(args)
}

fun Application.module() {
    val log = LoggerFactory.getLogger("com.campuslostfound.backend.Application")
    DatabaseFactory.init(environment.config)
    DatabaseSchema.init { DatabaseFactory.connection() }

    val uploadsDir = environment.config.propertyOrNull("storage.uploadsDir")?.getString() ?: "./uploads/items"
    val imageStorageService = ImageStorageService(uploadsDir)
    val userRepository = UserRepository()
    val sessionRepository = SessionRepository()
    val sessionService = SessionService(sessionRepository)
    val passwordResetTokenRepository = PasswordResetTokenRepository()
    val smtpEmailService = SmtpEmailService(
        enabled = environment.config.propertyOrNull("smtp.enabled")?.getString()?.toBooleanStrictOrNull() ?: false,
        host = environment.config.propertyOrNull("smtp.host")?.getString(),
        port = environment.config.propertyOrNull("smtp.port")?.getString()?.toIntOrNull() ?: 587,
        username = environment.config.propertyOrNull("smtp.username")?.getString(),
        password = environment.config.propertyOrNull("smtp.password")?.getString(),
        fromEmail = environment.config.propertyOrNull("smtp.fromEmail")?.getString(),
        fromName = environment.config.propertyOrNull("smtp.fromName")?.getString() ?: "مفقودات المعهد",
        useStartTls = environment.config.propertyOrNull("smtp.startTls")?.getString()?.toBooleanStrictOrNull() ?: true,
        useSsl = environment.config.propertyOrNull("smtp.ssl")?.getString()?.toBooleanStrictOrNull() ?: false
    )
    val resetBaseUrl = environment.config.propertyOrNull("app.passwordReset.baseUrl")?.getString().orEmpty()
    log.info(
        "SMTP startup configured={} host={} port={} startTls={} ssl={} resetUrlConfigured={}",
        smtpEmailService.isConfigured(),
        environment.config.propertyOrNull("smtp.host")?.getString() ?: "(none)",
        environment.config.propertyOrNull("smtp.port")?.getString() ?: "587",
        environment.config.propertyOrNull("smtp.startTls")?.getString() ?: "true",
        environment.config.propertyOrNull("smtp.ssl")?.getString() ?: "false",
        resetBaseUrl.isNotBlank()
    )
    val resetTtlMinutes = environment.config.propertyOrNull("app.passwordReset.tokenTtlMinutes")?.getString()?.toLongOrNull() ?: 15L
    val authService = AuthService(
        userRepository = userRepository,
        sessionService = sessionService,
        passwordResetTokenRepository = passwordResetTokenRepository,
        emailService = smtpEmailService,
        resetBaseUrl = resetBaseUrl,
        resetTokenTtlMinutes = resetTtlMinutes
    )
    val itemService = ItemService(ItemRepository(), imageStorageService)
    val adminService = AdminService(AdminRepository())

    configureSerialization()
    configureRouting(authService, sessionService, itemService, imageStorageService, adminService, userRepository)
}
