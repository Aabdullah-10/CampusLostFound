package com.campuslostfound.backend.routes

import com.campuslostfound.backend.models.ApiResponse
import com.campuslostfound.backend.models.ForgotPasswordRequest
import com.campuslostfound.backend.models.LoginRequest
import com.campuslostfound.backend.models.RegisterRequest
import com.campuslostfound.backend.models.ResetPasswordRequest
import com.campuslostfound.backend.services.AuthService
import com.campuslostfound.backend.services.ConflictException
import com.campuslostfound.backend.services.InvalidCredentialsException
import com.campuslostfound.backend.services.PasswordResetDeliveryException
import com.campuslostfound.backend.services.ResetTokenException
import com.campuslostfound.backend.services.SessionService
import com.campuslostfound.backend.services.ValidationException
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.header
import io.ktor.server.request.receive
import io.ktor.server.request.host
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import java.sql.SQLException
import java.util.ArrayDeque
import java.util.concurrent.ConcurrentHashMap

private class RegisterRateLimiter(
    private val maxAttempts: Int = 10,
    private val windowMs: Long = 10 * 60 * 1000L
) {
    private val attempts = ConcurrentHashMap<String, ArrayDeque<Long>>()

    @Synchronized
    fun allow(key: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        val queue = attempts.getOrPut(key) { ArrayDeque() }
        while (queue.isNotEmpty() && nowMs - queue.first() > windowMs) {
            queue.removeFirst()
        }
        if (queue.size >= maxAttempts) {
            return false
        }
        queue.addLast(nowMs)
        return true
    }
}

private val registerRateLimiter = RegisterRateLimiter()

fun Route.authRoutes(authService: AuthService, sessionService: SessionService) {
    route("/auth") {
        post("/register") {
            val ip = call.request.header("X-Forwarded-For")?.substringBefore(",")?.trim()?.ifBlank { null }
                ?: call.request.host()
            if (!registerRateLimiter.allow(ip)) {
                call.respond(
                    HttpStatusCode.TooManyRequests,
                    ApiResponse<Unit>(success = false, message = "محاولات كثيرة. حاول مرة أخرى لاحقًا")
                )
                return@post
            }
            val request = try {
                call.receive<RegisterRequest>()
            } catch (_: Exception) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ApiResponse<Unit>(success = false, message = "?????? ????? ??? ?????")
                )
                return@post
            }

            try {
                val session = authService.register(request)
                call.respond(
                    HttpStatusCode.Created,
                    ApiResponse(success = true, message = "?? ????? ?????? ?????", data = session)
                )
            } catch (e: ValidationException) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ApiResponse(success = false, message = "???? ?????? ?? ???????? ???????", data = e.errors)
                )
            } catch (e: ConflictException) {
                call.respond(
                    HttpStatusCode.Conflict,
                    ApiResponse(success = false, message = e.messageText, data = mapOf("field" to e.field))
                )
            } catch (e: SQLException) {
                val message = e.message.orEmpty()
                when {
                    message.contains("UQ_Users_Email", ignoreCase = true) || (message.contains("Email", ignoreCase = true) && message.contains("duplicate", ignoreCase = true)) -> {
                        call.respond(
                            HttpStatusCode.Conflict,
                            ApiResponse(success = false, message = "?????? ?????????? ???? ??????", data = mapOf("field" to "email"))
                        )
                    }
                    message.contains("UQ_Users_PhoneNumber", ignoreCase = true) || (message.contains("PhoneNumber", ignoreCase = true) && message.contains("duplicate", ignoreCase = true)) -> {
                        call.respond(
                            HttpStatusCode.Conflict,
                            ApiResponse(success = false, message = "??? ?????? ???? ??????", data = mapOf("field" to "phoneNumber"))
                        )
                    }
                    else -> {
                        call.respond(
                            HttpStatusCode.InternalServerError,
                            ApiResponse<Unit>(success = false, message = "??? ??? ?? ??????. ???? ???????? ??????")
                        )
                    }
                }
            } catch (_: Exception) {
                call.respond(
                    HttpStatusCode.InternalServerError,
                    ApiResponse<Unit>(success = false, message = "??? ??? ??? ?????. ???? ???????? ??????")
                )
            }
        }

        post("/login") {
            val request = try {
                call.receive<LoginRequest>()
            } catch (_: Exception) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ApiResponse<Unit>(success = false, message = "?????? ????? ??? ?????")
                )
                return@post
            }

            try {
                val session = authService.login(request)
                call.respond(
                    HttpStatusCode.OK,
                    ApiResponse(success = true, message = "?? ????? ?????? ?????", data = session)
                )
            } catch (e: ValidationException) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ApiResponse(success = false, message = "???? ?????? ?? ???????? ???????", data = e.errors)
                )
            } catch (e: InvalidCredentialsException) {
                call.respond(
                    HttpStatusCode.Unauthorized,
                    ApiResponse<Unit>(success = false, message = e.message ?: "?????? ?????? ??? ?????")
                )
            } catch (_: SQLException) {
                call.respond(
                    HttpStatusCode.InternalServerError,
                    ApiResponse<Unit>(success = false, message = "??? ??? ?? ??????. ???? ???????? ??????")
                )
            } catch (_: Exception) {
                call.respond(
                    HttpStatusCode.InternalServerError,
                    ApiResponse<Unit>(success = false, message = "??? ??? ??? ?????. ???? ???????? ??????")
                )
            }
        }

        post("/forgot-password") {
            val request = try {
                call.receive<ForgotPasswordRequest>()
            } catch (_: Exception) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ApiResponse<Unit>(success = false, message = "?????? ????? ??? ?????")
                )
                return@post
            }

            try {
                authService.requestPasswordReset(request)
                call.respond(
                    HttpStatusCode.OK,
                    ApiResponse<Unit>(
                        success = true,
                        message = "??? ??? ?????? ??? ?????? ???????? ???????? ???? ??? ?? ????? ?????? ???????? ??????? ?????? ?? ?????? ??? ?????."
                    )
                )
            } catch (e: ValidationException) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ApiResponse(success = false, message = "???? ?????? ?? ???????? ???????", data = e.errors)
                )
            } catch (_: PasswordResetDeliveryException) {
                call.respond(
                    HttpStatusCode.ServiceUnavailable,
                    ApiResponse<Unit>(success = false, message = "???? ????? ???? ??????? ??????. ???? ???????? ??????.")
                )
            } catch (_: SQLException) {
                call.respond(
                    HttpStatusCode.InternalServerError,
                    ApiResponse<Unit>(success = false, message = "??? ??? ?? ??????. ???? ???????? ??????")
                )
            } catch (_: Exception) {
                call.respond(
                    HttpStatusCode.InternalServerError,
                    ApiResponse<Unit>(success = false, message = "??? ??? ??? ?????. ???? ???????? ??????")
                )
            }
        }

        post("/reset-password") {
            val request = try {
                call.receive<ResetPasswordRequest>()
            } catch (_: Exception) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ApiResponse<Unit>(success = false, message = "?????? ????? ??? ?????")
                )
                return@post
            }

            try {
                authService.resetPassword(request)
                call.respond(
                    HttpStatusCode.OK,
                    ApiResponse<Unit>(success = true, message = "?? ????? ????? ???? ?????? ?????. ????? ?????? ?????? ??????? ????????.")
                )
            } catch (e: ValidationException) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ApiResponse(success = false, message = "???? ?????? ?? ???????? ???????", data = e.errors)
                )
            } catch (e: ResetTokenException) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ApiResponse<Unit>(success = false, message = e.message ?: "???? ??????? ??? ???? ?? ??????")
                )
            } catch (_: SQLException) {
                call.respond(
                    HttpStatusCode.InternalServerError,
                    ApiResponse<Unit>(success = false, message = "??? ??? ?? ??????. ???? ???????? ??????")
                )
            } catch (_: Exception) {
                call.respond(
                    HttpStatusCode.InternalServerError,
                    ApiResponse<Unit>(success = false, message = "??? ??? ??? ?????. ???? ???????? ??????")
                )
            }
        }

        get("/session") {
            val token = bearerToken(call.request.header("Authorization"))
            if (token == null || !sessionService.isTokenValid(token)) {
                call.respond(HttpStatusCode.Unauthorized, ApiResponse<Unit>(success = false, message = "?????? ??? ?????"))
                return@get
            }
            call.respond(HttpStatusCode.OK, ApiResponse(success = true, message = "?????? ?????", data = mapOf("authenticated" to true)))
        }

        post("/logout") {
            val token = bearerToken(call.request.header("Authorization"))
            if (token == null || !sessionService.isTokenValid(token)) {
                call.respond(HttpStatusCode.Unauthorized, ApiResponse<Unit>(success = false, message = "?????? ??? ?????"))
                return@post
            }
            sessionService.revokeToken(token)
            call.respond(HttpStatusCode.OK, ApiResponse<Unit>(success = true, message = "?? ????? ?????? ?????"))
        }
    }
}

private fun bearerToken(header: String?): String? {
    if (header.isNullOrBlank()) return null
    val prefix = "Bearer "
    if (!header.startsWith(prefix, ignoreCase = true)) return null
    return header.substring(prefix.length).trim().takeIf { it.isNotBlank() }
}
