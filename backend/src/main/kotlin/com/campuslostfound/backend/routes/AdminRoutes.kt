package com.campuslostfound.backend.routes

import com.campuslostfound.backend.models.AdminDeliveryRequest
import com.campuslostfound.backend.models.ApiResponse
import com.campuslostfound.backend.models.CreateItemRequest
import com.campuslostfound.backend.models.AdminRejectRequest
import com.campuslostfound.backend.repositories.UserRepository
import com.campuslostfound.backend.services.AdminConflictException
import com.campuslostfound.backend.services.AdminNotFoundException
import com.campuslostfound.backend.services.AdminService
import com.campuslostfound.backend.services.AdminValidationException
import com.campuslostfound.backend.services.SessionService
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.header
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import java.sql.SQLException

private sealed class AdminAuthResult {
    data class Authorized(val userId: Long) : AdminAuthResult()
    object Unauthorized : AdminAuthResult()
    object Forbidden : AdminAuthResult()
}

fun Route.adminRoutes(
    adminService: AdminService,
    sessionService: SessionService,
    userRepository: UserRepository
) {
    route("/admin") {
        get("/stats") {
            val adminId = requireAdmin(call, sessionService, userRepository) ?: return@get
            try {
                val result = adminService.stats()
                call.respond(HttpStatusCode.OK, ApiResponse(success = true, message = "تم جلب الإحصائيات", data = result))
            } catch (e: Exception) {
                call.respondAdminError(e)
            }
        }

        get("/reports") {
            requireAdmin(call, sessionService, userRepository) ?: return@get
            val pageRaw = call.request.queryParameters["page"]
            val limitRaw = call.request.queryParameters["limit"]
            val page = pageRaw?.toIntOrNull()
            val limit = limitRaw?.toIntOrNull()
            if ((pageRaw != null && page == null) || (limitRaw != null && limit == null)) {
                call.respond(HttpStatusCode.BadRequest, ApiResponse<Unit>(success = false, message = "رقم الصفحة أو الحد غير صالح"))
                return@get
            }
            try {
                val result = adminService.reports(
                    status = call.request.queryParameters["status"],
                    q = call.request.queryParameters["q"],
                    page = page,
                    limit = limit
                )
                call.respond(HttpStatusCode.OK, ApiResponse(success = true, message = "تم جلب البلاغات", data = result))
            } catch (e: Exception) {
                call.respondAdminError(e)
            }
        }

        get("/reports/{id}") {
            requireAdmin(call, sessionService, userRepository) ?: return@get
            val reportId = call.parameters["id"]?.toLongOrNull()
            if (reportId == null) {
                call.respond(HttpStatusCode.BadRequest, ApiResponse<Unit>(success = false, message = "رقم البلاغ غير صالح"))
                return@get
            }
            try {
                val result = adminService.report(reportId)
                call.respond(HttpStatusCode.OK, ApiResponse(success = true, message = "تم جلب البلاغ", data = result))
            } catch (e: Exception) {
                call.respondAdminError(e)
            }
        }

        post("/reports/{id}/approve") {
            val adminId = requireAdmin(call, sessionService, userRepository) ?: return@post
            val reportId = call.parameters["id"]?.toLongOrNull()
            if (reportId == null) {
                call.respond(HttpStatusCode.BadRequest, ApiResponse<Unit>(success = false, message = "رقم البلاغ غير صالح"))
                return@post
            }
            try {
                val result = adminService.approveReport(reportId, adminId)
                call.respond(HttpStatusCode.OK, ApiResponse(success = true, message = "تم اعتماد البلاغ", data = result))
            } catch (e: Exception) {
                call.respondAdminError(e)
            }
        }

        post("/reports/{id}/reject") {
            val adminId = requireAdmin(call, sessionService, userRepository) ?: return@post
            val reportId = call.parameters["id"]?.toLongOrNull()
            if (reportId == null) {
                call.respond(HttpStatusCode.BadRequest, ApiResponse<Unit>(success = false, message = "رقم البلاغ غير صالح"))
                return@post
            }
            val request = try {
                call.receive<AdminRejectRequest>()
            } catch (_: Exception) {
                call.respond(HttpStatusCode.BadRequest, ApiResponse<Unit>(success = false, message = "بيانات الطلب غير صالحة"))
                return@post
            }
            try {
                val result = adminService.rejectReport(reportId, adminId, request)
                call.respond(HttpStatusCode.OK, ApiResponse(success = true, message = "تم رفض البلاغ", data = result))
            } catch (e: Exception) {
                call.respondAdminError(e)
            }
        }

        get("/items") {
            requireAdmin(call, sessionService, userRepository) ?: return@get
            val pageRaw = call.request.queryParameters["page"]
            val limitRaw = call.request.queryParameters["limit"]
            val page = pageRaw?.toIntOrNull()
            val limit = limitRaw?.toIntOrNull()
            if ((pageRaw != null && page == null) || (limitRaw != null && limit == null)) {
                call.respond(HttpStatusCode.BadRequest, ApiResponse<Unit>(success = false, message = "رقم الصفحة أو الحد غير صالح"))
                return@get
            }
            try {
                val result = adminService.items(
                    status = call.request.queryParameters["status"],
                    q = call.request.queryParameters["q"],
                    page = page,
                    limit = limit
                )
                call.respond(HttpStatusCode.OK, ApiResponse(success = true, message = "تم جلب العناصر", data = result))
            } catch (e: Exception) {
                call.respondAdminError(e)
            }
        }

        post("/items/{key}/deliver") {
            val adminId = requireAdmin(call, sessionService, userRepository) ?: return@post
            val key = call.parameters["key"].orEmpty()
            val request = try {
                call.receive<AdminDeliveryRequest>()
            } catch (_: Exception) {
                call.respond(HttpStatusCode.BadRequest, ApiResponse<Unit>(success = false, message = "بيانات الطلب غير صالحة"))
                return@post
            }
            try {
                val result = adminService.deliverItem(key, adminId, request)
                call.respond(HttpStatusCode.OK, ApiResponse(success = true, message = "تم تسليم العنصر", data = result))
            } catch (e: Exception) {
                call.respondAdminError(e)
            }
        }

        put("/items/{key}") {
            requireAdmin(call, sessionService, userRepository) ?: return@put
            val key = call.parameters["key"].orEmpty()
            val request = try {
                call.receive<CreateItemRequest>()
            } catch (_: Exception) {
                call.respond(HttpStatusCode.BadRequest, ApiResponse<Unit>(success = false, message = "بيانات الطلب غير صالحة"))
                return@put
            }
            try {
                val result = adminService.updateItem(key, request)
                call.respond(HttpStatusCode.OK, ApiResponse(success = true, message = "تم تحديث العنصر", data = result))
            } catch (e: Exception) {
                call.respondAdminError(e)
            }
        }

        delete("/items/{key}") {
            requireAdmin(call, sessionService, userRepository) ?: return@delete
            val key = call.parameters["key"].orEmpty()
            try {
                adminService.deleteItem(key)
                call.respond(HttpStatusCode.OK, ApiResponse<Unit>(success = true, message = "تم حذف العنصر"))
            } catch (e: Exception) {
                call.respondAdminError(e)
            }
        }

        get("/lookups") {
            requireAdmin(call, sessionService, userRepository) ?: return@get
            try {
                val result = adminService.lookups()
                call.respond(HttpStatusCode.OK, ApiResponse(success = true, message = "تم جلب القوائم", data = result))
            } catch (e: Exception) {
                call.respondAdminError(e)
            }
        }
    }
}

private suspend fun requireAdmin(
    call: ApplicationCall,
    sessionService: SessionService,
    userRepository: UserRepository
): Long? {
    val token = bearerToken(call.request.header("Authorization"))
    if (token == null) {
        call.respond(HttpStatusCode.Unauthorized, ApiResponse<Unit>(success = false, message = "يجب تسجيل الدخول أولاً"))
        return null
    }
    val userId = sessionService.userIdForToken(token)
    if (userId == null) {
        call.respond(HttpStatusCode.Unauthorized, ApiResponse<Unit>(success = false, message = "يجب تسجيل الدخول أولاً"))
        return null
    }
    val role = userRepository.findById(userId)?.role
    if (role == null) {
        call.respond(HttpStatusCode.Unauthorized, ApiResponse<Unit>(success = false, message = "يجب تسجيل الدخول أولاً"))
        return null
    }
    if (!role.equals("admin", ignoreCase = true)) {
        call.respond(HttpStatusCode.Forbidden, ApiResponse<Unit>(success = false, message = "غير مصرح لك بالوصول"))
        return null
    }
    return userId
}

private fun bearerToken(header: String?): String? {
    if (header.isNullOrBlank()) return null
    val prefix = "Bearer "
    if (!header.startsWith(prefix, ignoreCase = true)) return null
    return header.substring(prefix.length).trim().takeIf { it.isNotBlank() }
}

private suspend fun ApplicationCall.respondAdminError(e: Exception) {
    when (e) {
        is AdminValidationException -> respond(
            HttpStatusCode.BadRequest,
            ApiResponse(success = false, message = e.message ?: "بيانات غير صالحة", data = e.fieldErrors.takeIf { it.isNotEmpty() })
        )
        is AdminNotFoundException -> respond(
            HttpStatusCode.NotFound,
            ApiResponse<Unit>(success = false, message = e.message ?: "العنصر غير موجود")
        )
        is AdminConflictException -> respond(
            HttpStatusCode.Conflict,
            ApiResponse<Unit>(success = false, message = e.message ?: "حالة العنصر غير صالحة")
        )
        is SQLException -> respond(
            HttpStatusCode.InternalServerError,
            ApiResponse<Unit>(success = false, message = "حدث خطأ أثناء الوصول إلى قاعدة البيانات")
        )
        else -> respond(
            HttpStatusCode.InternalServerError,
            ApiResponse<Unit>(success = false, message = "حدث خطأ غير متوقع")
        )
    }
}
