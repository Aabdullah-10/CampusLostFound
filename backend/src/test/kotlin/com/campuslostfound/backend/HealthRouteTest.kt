package com.campuslostfound.backend

import com.campuslostfound.backend.plugins.configureRouting
import com.campuslostfound.backend.repositories.ItemRepository
import com.campuslostfound.backend.repositories.PasswordResetTokenRepository
import com.campuslostfound.backend.repositories.SessionRepository
import com.campuslostfound.backend.repositories.AdminRepository
import com.campuslostfound.backend.repositories.UserRepository
import com.campuslostfound.backend.services.AdminService
import com.campuslostfound.backend.services.AuthService
import com.campuslostfound.backend.services.ImageStorageService
import com.campuslostfound.backend.services.ItemService
import com.campuslostfound.backend.services.SessionService
import com.campuslostfound.backend.services.SmtpEmailService
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.config.MapApplicationConfig
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HealthRouteTest {

    @Test
    fun `test health endpoint`() = testApplication {
        environment {
            config = MapApplicationConfig(
                "db.host" to "localhost",
                "db.port" to "1433",
                "db.name" to "CampusLostFoundDB",
                "db.user" to "",
                "db.password" to "",
                "db.integratedSecurity" to "false",
                "db.encrypt" to "true",
                "db.trustServerCertificate" to "true"
            )
        }
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true; prettyPrint = false })
        }
        application {
            val sessionService = SessionService(SessionRepository())
            val userRepository = UserRepository()
            val authService = AuthService(
                userRepository = userRepository,
                sessionService = sessionService,
                passwordResetTokenRepository = PasswordResetTokenRepository(),
                emailService = SmtpEmailService(false, null, 587, null, null, null, "test", true, false),
                resetBaseUrl = "http://localhost/reset-password",
                resetTokenTtlMinutes = 15
            )
            val imageStorage = ImageStorageService(createTempDirectory().toString())
            configureRouting(
                authService,
                sessionService,
                ItemService(ItemRepository(), imageStorage),
                imageStorage,
                AdminService(AdminRepository()),
                userRepository
            )
        }
        val response = client.get("/health")
        assertEquals(HttpStatusCode.OK, response.status)
        assertTrue(response.bodyAsText().contains("ok"))
    }

}
