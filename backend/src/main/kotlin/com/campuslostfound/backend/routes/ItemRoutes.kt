package com.campuslostfound.backend.routes

import com.campuslostfound.backend.models.ApiResponse
import com.campuslostfound.backend.models.CreateItemRequest
import com.campuslostfound.backend.models.ImageUploadData
import com.campuslostfound.backend.services.ImageStorageException
import com.campuslostfound.backend.services.ImageStorageService
import com.campuslostfound.backend.services.ItemForbiddenException
import com.campuslostfound.backend.services.ItemNotFoundException
import com.campuslostfound.backend.services.ItemService
import com.campuslostfound.backend.services.ItemValidationException
import com.campuslostfound.backend.services.SessionService
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.PartData
import io.ktor.http.content.forEachPart
import io.ktor.server.http.content.LocalFileContent
import io.ktor.server.request.header
import io.ktor.server.request.receive
import io.ktor.server.request.receiveMultipart
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import io.ktor.utils.io.readRemaining
import kotlinx.io.readByteArray
import java.sql.SQLException

fun Route.itemRoutes(itemService: ItemService, sessionService: SessionService, imageStorageService: ImageStorageService) {
    route("/api/items") {
        get {
            val token = bearerToken(call.request.header("Authorization"))
            val requesterUserId = token?.let { sessionService.userIdForToken(it) }
            val type = call.request.queryParameters["type"]
            val query = call.request.queryParameters["query"]
            val location = call.request.queryParameters["location"]
            val category = call.request.queryParameters["category"]
            val owner = call.request.queryParameters["owner"]
            val publicationStatus = call.request.queryParameters["publicationStatus"]
            val ownerId = when (owner) {
                null -> null
                "me" -> requesterUserId
                else -> owner.toLongOrNull()
            }
            if (owner == "me" && requesterUserId == null) {
                call.respond(HttpStatusCode.Unauthorized, ApiResponse<Unit>(success = false, message = "???? ????? ?????? ?????"))
                return@get
            }
            if (owner != null && owner != "me" && ownerId == null) {
                call.respond(HttpStatusCode.BadRequest, ApiResponse<Unit>(success = false, message = "???? ???????? ??? ????"))
                return@get
            }
            if (publicationStatus != null && publicationStatus.equals("DRAFT", true) && (ownerId == null || requesterUserId != ownerId)) {
                call.respond(HttpStatusCode.Forbidden, ApiResponse<Unit>(success = false, message = "??? ???? ?? ???? ????????"))
                return@get
            }
            try {
                val result = itemService.feed(
                    type = type,
                    query = query,
                    location = location,
                    category = category,
                    ownerId = ownerId,
                    requesterUserId = requesterUserId,
                    limit = call.request.queryParameters["limit"]?.toIntOrNull(),
                    offset = call.request.queryParameters["offset"]?.toIntOrNull(),
                    publicationStatus = publicationStatus ?: "PUBLISHED"
                )
                call.respond(HttpStatusCode.OK, ApiResponse(success = true, message = "?? ??? ??????? ?????", data = result))
            } catch (e: ItemValidationException) {
                call.respond(HttpStatusCode.BadRequest, ApiResponse(success = false, message = e.message ?: "???? ?????? ?? ???????? ???????", data = e.fieldErrors.takeIf { it.isNotEmpty() }))
            } catch (_: SQLException) {
                call.respond(HttpStatusCode.InternalServerError, ApiResponse<Unit>(success = false, message = "??? ??? ?? ????? ????????"))
            } catch (_: Exception) {
                call.respond(HttpStatusCode.InternalServerError, ApiResponse<Unit>(success = false, message = "??? ??? ??? ?????"))
            }
        }

        get("/my-drafts") {
            val userId = requireUserId(call.request.header("Authorization"), sessionService) ?: run {
                call.respond(HttpStatusCode.Unauthorized, ApiResponse<Unit>(success = false, message = "???? ????? ?????? ?????"))
                return@get
            }
            try {
                val result = itemService.myDrafts(userId)
                call.respond(HttpStatusCode.OK, ApiResponse(success = true, message = "?? ??? ???????? ?????", data = result))
            } catch (_: SQLException) {
                call.respond(HttpStatusCode.InternalServerError, ApiResponse<Unit>(success = false, message = "??? ??? ?? ????? ????????"))
            } catch (_: Exception) {
                call.respond(HttpStatusCode.InternalServerError, ApiResponse<Unit>(success = false, message = "??? ??? ??? ?????"))
            }
        }

        post {
            val userId = requireUserId(call.request.header("Authorization"), sessionService) ?: run {
                call.respond(HttpStatusCode.Unauthorized, ApiResponse<Unit>(success = false, message = "???? ????? ?????? ?????"))
                return@post
            }
            val request = try {
                call.receive<CreateItemRequest>()
            } catch (_: Exception) {
                call.respond(HttpStatusCode.BadRequest, ApiResponse<Unit>(success = false, message = "?????? ????? ??? ?????"))
                return@post
            }
            try {
                val item = itemService.createFound(userId, request)
                val message = if (request.draft) "?? ??? ??????? ?????" else "?? ??? ?????? ?????"
                call.respond(HttpStatusCode.Created, ApiResponse(success = true, message = message, data = item))
            } catch (e: ItemValidationException) {
                call.respond(HttpStatusCode.BadRequest, ApiResponse(success = false, message = e.message ?: "???? ?????? ?? ???????? ???????", data = e.fieldErrors.takeIf { it.isNotEmpty() }))
            } catch (_: SQLException) {
                call.respond(HttpStatusCode.InternalServerError, ApiResponse<Unit>(success = false, message = "??? ??? ?? ????? ????????"))
            } catch (_: Exception) {
                call.respond(HttpStatusCode.InternalServerError, ApiResponse<Unit>(success = false, message = "??? ??? ??? ?????"))
            }
        }

        post("/found") {
            val userId = requireUserId(call.request.header("Authorization"), sessionService) ?: run {
                call.respond(HttpStatusCode.Unauthorized, ApiResponse<Unit>(success = false, message = "???? ????? ?????? ?????"))
                return@post
            }
            val request = try {
                call.receive<CreateItemRequest>()
            } catch (_: Exception) {
                call.respond(HttpStatusCode.BadRequest, ApiResponse<Unit>(success = false, message = "?????? ????? ??? ?????"))
                return@post
            }
            try {
                val item = itemService.createFound(userId, request.copy(type = "found"))
                val message = if (request.draft) "?? ??? ??????? ?????" else "?? ??? ?????? ?????"
                call.respond(HttpStatusCode.Created, ApiResponse(success = true, message = message, data = item))
            } catch (e: ItemValidationException) {
                call.respond(HttpStatusCode.BadRequest, ApiResponse(success = false, message = e.message ?: "???? ?????? ?? ???????? ???????", data = e.fieldErrors.takeIf { it.isNotEmpty() }))
            } catch (_: SQLException) {
                call.respond(HttpStatusCode.InternalServerError, ApiResponse<Unit>(success = false, message = "??? ??? ?? ????? ????????"))
            } catch (_: Exception) {
                call.respond(HttpStatusCode.InternalServerError, ApiResponse<Unit>(success = false, message = "??? ??? ??? ?????"))
            }
        }

        put("/found/{id}") {
            val userId = requireUserId(call.request.header("Authorization"), sessionService) ?: run {
                call.respond(HttpStatusCode.Unauthorized, ApiResponse<Unit>(success = false, message = "???? ????? ?????? ?????"))
                return@put
            }
            val id = call.parameters["id"]?.toLongOrNull()
            if (id == null) {
                call.respond(HttpStatusCode.BadRequest, ApiResponse<Unit>(success = false, message = "???? ?????? ??? ????"))
                return@put
            }
            val request = try {
                call.receive<CreateItemRequest>()
            } catch (_: Exception) {
                call.respond(HttpStatusCode.BadRequest, ApiResponse<Unit>(success = false, message = "?????? ????? ??? ?????"))
                return@put
            }
            try {
                val item = itemService.updateFound(userId, "found-$id", request.copy(type = "found"))
                val message = if (request.draft) "?? ??? ??????? ?????" else "?? ??? ?????? ?????"
                call.respond(HttpStatusCode.OK, ApiResponse(success = true, message = message, data = item))
            } catch (e: ItemValidationException) {
                call.respond(HttpStatusCode.BadRequest, ApiResponse(success = false, message = e.message ?: "???? ?????? ?? ???????? ???????", data = e.fieldErrors.takeIf { it.isNotEmpty() }))
            } catch (e: ItemNotFoundException) {
                call.respond(HttpStatusCode.NotFound, ApiResponse<Unit>(success = false, message = e.message ?: "?????? ??? ?????"))
            } catch (e: ItemForbiddenException) {
                call.respond(HttpStatusCode.Forbidden, ApiResponse<Unit>(success = false, message = e.message ?: "??? ???? ??"))
            } catch (_: SQLException) {
                call.respond(HttpStatusCode.InternalServerError, ApiResponse<Unit>(success = false, message = "??? ??? ?? ????? ????????"))
            } catch (_: Exception) {
                call.respond(HttpStatusCode.InternalServerError, ApiResponse<Unit>(success = false, message = "??? ??? ??? ?????"))
            }
        }

        post("/found/{id}/publish") {
            val userId = requireUserId(call.request.header("Authorization"), sessionService) ?: run {
                call.respond(HttpStatusCode.Unauthorized, ApiResponse<Unit>(success = false, message = "???? ????? ?????? ?????"))
                return@post
            }
            val id = call.parameters["id"]?.toLongOrNull()
            if (id == null) {
                call.respond(HttpStatusCode.BadRequest, ApiResponse<Unit>(success = false, message = "???? ?????? ??? ????"))
                return@post
            }
            try {
                val item = itemService.publishFound(userId, "found-$id")
                call.respond(HttpStatusCode.OK, ApiResponse(success = true, message = "?? ??? ?????? ?????", data = item))
            } catch (e: ItemValidationException) {
                call.respond(HttpStatusCode.BadRequest, ApiResponse(success = false, message = e.message ?: "???? ?????? ?? ???????? ???????", data = e.fieldErrors.takeIf { it.isNotEmpty() }))
            } catch (e: ItemNotFoundException) {
                call.respond(HttpStatusCode.NotFound, ApiResponse<Unit>(success = false, message = e.message ?: "?????? ??? ?????"))
            } catch (e: ItemForbiddenException) {
                call.respond(HttpStatusCode.Forbidden, ApiResponse<Unit>(success = false, message = e.message ?: "??? ???? ??"))
            } catch (_: SQLException) {
                call.respond(HttpStatusCode.InternalServerError, ApiResponse<Unit>(success = false, message = "??? ??? ?? ????? ????????"))
            } catch (_: Exception) {
                call.respond(HttpStatusCode.InternalServerError, ApiResponse<Unit>(success = false, message = "??? ??? ??? ?????"))
            }
        }

        post("/images") {
            val userId = requireUserId(call.request.header("Authorization"), sessionService) ?: run {
                call.respond(HttpStatusCode.Unauthorized, ApiResponse<Unit>(success = false, message = "???? ????? ?????? ?????"))
                return@post
            }
            try {
                val multipart = call.receiveMultipart()
                var imageBytes: ByteArray? = null
                var contentType: String? = null
                var tooLarge = false
                multipart.forEachPart { part ->
                    if (part is PartData.FileItem && part.name == "image" && imageBytes == null && !tooLarge) {
                        contentType = part.contentType?.toString()
                        val bytesRead = part.provider().readRemaining().readByteArray()
                        if (bytesRead.size > ImageStorageService.MAX_IMAGE_BYTES) {
                            tooLarge = true
                        } else {
                            imageBytes = bytesRead
                        }
                    }
                    part.dispose()
                }
                if (tooLarge) {
                    call.respond(HttpStatusCode.PayloadTooLarge, ApiResponse<Unit>(success = false, message = "??? ?????? ???? ????. ???? ?????? 10 ????????"))
                    return@post
                }
                val bytes = imageBytes ?: run {
                    call.respond(HttpStatusCode.BadRequest, ApiResponse<Unit>(success = false, message = "?? ??? ?????? ????"))
                    return@post
                }
                val imageUrl = imageStorageService.save(bytes, contentType)
                call.respond(HttpStatusCode.Created, ApiResponse(success = true, message = "?? ??? ?????? ?????", data = ImageUploadData(imageUrl)))
            } catch (e: ImageStorageException) {
                call.respond(HttpStatusCode.fromValue(e.statusCode), ApiResponse<Unit>(success = false, message = e.message))
            } catch (_: Exception) {
                call.respond(HttpStatusCode.BadRequest, ApiResponse<Unit>(success = false, message = "???? ??? ??????"))
            }
        }

        get("/{key}") {
            val token = bearerToken(call.request.header("Authorization"))
            val requesterUserId = token?.let { sessionService.userIdForToken(it) }
            val key = call.parameters["key"].orEmpty()
            try {
                val item = itemService.detail(key, requesterUserId)
                if (item == null) {
                    call.respond(HttpStatusCode.NotFound, ApiResponse<Unit>(success = false, message = "?????? ??? ????? ?? ?? ????"))
                    return@get
                }
                if (item.publicationStatus == "DRAFT" && item.isMine.not()) {
                    call.respond(HttpStatusCode.NotFound, ApiResponse<Unit>(success = false, message = "?????? ??? ????? ?? ?? ????"))
                    return@get
                }
                call.respond(HttpStatusCode.OK, ApiResponse(success = true, message = "?? ??? ?????? ?????? ?????", data = item))
            } catch (_: SQLException) {
                call.respond(HttpStatusCode.InternalServerError, ApiResponse<Unit>(success = false, message = "??? ??? ?? ????? ????????"))
            } catch (_: Exception) {
                call.respond(HttpStatusCode.InternalServerError, ApiResponse<Unit>(success = false, message = "??? ??? ??? ?????"))
            }
        }
    }

    get("/uploads/items/{file}") {
        val fileName = call.parameters["file"].orEmpty()
        val file = imageStorageService.resolvePublicFile(fileName)
        if (file == null) {
            call.respond(HttpStatusCode.NotFound, ApiResponse<Unit>(success = false, message = "?????? ??? ??????"))
            return@get
        }
        val contentType = when (file.extension.lowercase()) {
            "jpg", "jpeg" -> ContentType.Image.JPEG
            "png" -> ContentType.Image.PNG
            else -> ContentType.Application.OctetStream
        }
        call.response.headers.append("Cache-Control", "private, max-age=3600")
        call.respond(LocalFileContent(file, contentType))
    }
}

private fun bearerToken(header: String?): String? {
    if (header.isNullOrBlank()) return null
    val prefix = "Bearer "
    if (!header.startsWith(prefix, ignoreCase = true)) return null
    return header.substring(prefix.length).trim().takeIf { it.isNotBlank() }
}

private fun requireUserId(header: String?, sessionService: SessionService): Long? {
    val token = bearerToken(header) ?: return null
    return sessionService.userIdForToken(token)
}
