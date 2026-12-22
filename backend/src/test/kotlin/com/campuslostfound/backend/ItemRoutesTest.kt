package com.campuslostfound.backend

import com.campuslostfound.backend.models.ItemDto
import com.campuslostfound.backend.plugins.configureRouting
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
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.config.MapApplicationConfig
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ItemRoutesTest {
    private val testJson = Json { ignoreUnknownKeys = true }

    @Test
    fun `create found item success without image`() = testApp { ctx ->
        val token = "token-a"
        ctx.sessions[token] = 101L

        val response = client.post("/api/items") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(validFoundBody(draft = true))
        }

        assertEquals(HttpStatusCode.Created, response.status)
        val body = testJson.parseToJsonElement(response.bodyAsText()).jsonObject
        assertTrue(body["success"]!!.jsonPrimitive.boolean)
        val data = body["data"]!!.jsonObject
        assertEquals("found", data["type"]!!.jsonPrimitive.content)
        assertEquals("????? ?????", data["title"]!!.jsonPrimitive.content)
        assertTrue(data["isMine"]!!.jsonPrimitive.boolean)
        assertEquals("WITH_FINDER", data["custodyStatus"]!!.jsonPrimitive.content)
        assertEquals("ELECTRONICS", data["category"]!!.jsonPrimitive.content)
        assertEquals("DRAFT", data["publicationStatus"]!!.jsonPrimitive.content)
    }

    @Test
    fun `upload image and create found item with image`() = testApp { ctx ->
        val token = "token-a"
        ctx.sessions[token] = 101L

        val upload = client.post("/api/items/images") {
            header(HttpHeaders.Authorization, "Bearer $token")
            setBody(
                MultiPartFormDataContent(
                    formData {
                        append("image", pngBytes(), io.ktor.http.Headers.build {
                            append(HttpHeaders.ContentType, "image/png")
                            append(HttpHeaders.ContentDisposition, "filename=\"x.png\"")
                        })
                    }
                )
            )
        }
        assertEquals(HttpStatusCode.Created, upload.status)
        val uploadData = testJson.parseToJsonElement(upload.bodyAsText()).jsonObject["data"]!!.jsonObject
        val imageUrl = uploadData["imageUrl"]!!.jsonPrimitive.content
        assertTrue(imageUrl.startsWith("/uploads/items/"))
        assertTrue(imageUrl.endsWith(".png"))

        val create = client.post("/api/items") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(validFoundBody(imageUrl = imageUrl))
        }
        assertEquals(HttpStatusCode.Created, create.status)
        val data = testJson.parseToJsonElement(create.bodyAsText()).jsonObject["data"]!!.jsonObject
        assertEquals(imageUrl, data["imageUrl"]!!.jsonPrimitive.content)

        val fileName = imageUrl.substringAfterLast('/')
        val served = client.get("/uploads/items/$fileName")
        assertEquals(HttpStatusCode.OK, served.status)
    }

    @Test
    fun `validation failures return 400`() = testApp { ctx ->
        val token = "token-a"
        ctx.sessions[token] = 101L

        val badBodies = listOf(
            validFoundBody(title = "a"),
            validFoundBody(category = "BAD"),
            validFoundBody(foundAt = Instant.now().plusSeconds(3600).toString()),
            validFoundBody(foundAt = Instant.now().minus(400, ChronoUnit.DAYS).toString()),
            validFoundBody(custodyStatus = "SOMEWHERE"),
            validFoundBody(phone = "123"),
            validFoundBody(imageUrl = "/uploads/items/not-real.png")
        )

        badBodies.forEach { payload ->
            val response = client.post("/api/items") {
                header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(payload)
            }
            assertEquals(HttpStatusCode.BadRequest, response.status)
            val body = testJson.parseToJsonElement(response.bodyAsText()).jsonObject
            assertFalse(body["success"]!!.jsonPrimitive.boolean)
        }
    }

    @Test
    fun `unauthenticated create and owner me are rejected`() = testApp {
        val create = client.post("/api/items") {
            contentType(ContentType.Application.Json)
            setBody(validFoundBody())
        }
        assertEquals(HttpStatusCode.Unauthorized, create.status)

        val ownerMe = client.get("/api/items?owner=me")
        assertEquals(HttpStatusCode.Unauthorized, ownerMe.status)
    }

    @Test
    fun `phone visibility and ownership rules`() = testApp { ctx ->
        val tokenA = "token-a"
        val tokenB = "token-b"
        ctx.sessions[tokenA] = 101L
        ctx.sessions[tokenB] = 202L

        val create = client.post("/api/items") {
            header(HttpHeaders.Authorization, "Bearer $tokenA")
            contentType(ContentType.Application.Json)
            setBody(validFoundBody(phone = "01012345678", showPhone = true, draft = true))
        }
        assertEquals(HttpStatusCode.Created, create.status)
        val created = testJson.parseToJsonElement(create.bodyAsText()).jsonObject["data"]!!.jsonObject
        val id = created["id"]!!.jsonPrimitive.content
        assertTrue(created["isMine"]!!.jsonPrimitive.boolean)
        assertEquals("01012345678", created["phone"]!!.jsonPrimitive.content)

        val listB = client.get("/api/items") { header(HttpHeaders.Authorization, "Bearer $tokenB") }
        assertEquals(HttpStatusCode.OK, listB.status)
        val itemsB = testJson.parseToJsonElement(listB.bodyAsText()).jsonObject["data"]!!.jsonObject["items"]!!.jsonArray
        assertTrue(itemsB.none { it.jsonObject["id"]!!.jsonPrimitive.content == id })

        val myDraftsA = client.get("/api/items/my-drafts") { header(HttpHeaders.Authorization, "Bearer $tokenA") }
        assertEquals(HttpStatusCode.OK, myDraftsA.status)
        val myDraftItems = testJson.parseToJsonElement(myDraftsA.bodyAsText()).jsonObject["data"]!!.jsonObject["items"]!!.jsonArray
        assertTrue(myDraftItems.any { it.jsonObject["id"]!!.jsonPrimitive.content == id })

        val detailA = client.get("/api/items/$id") { header(HttpHeaders.Authorization, "Bearer $tokenA") }
        val detailAData = testJson.parseToJsonElement(detailA.bodyAsText()).jsonObject["data"]!!.jsonObject
        assertEquals("01012345678", detailAData["phone"]!!.jsonPrimitive.content)

        val detailB = client.get("/api/items/$id") { header(HttpHeaders.Authorization, "Bearer $tokenB") }
        val detailBBody = testJson.parseToJsonElement(detailB.bodyAsText()).jsonObject
        assertFalse(detailBBody["success"]!!.jsonPrimitive.boolean)
    }

    @Test
    fun `invalid and oversized image and traversal are rejected`() = testApp { ctx ->
        val token = "token-a"
        ctx.sessions[token] = 101L

        val invalid = client.post("/api/items/images") {
            header(HttpHeaders.Authorization, "Bearer $token")
            setBody(
                MultiPartFormDataContent(
                    formData {
                        append("image", byteArrayOf(1, 2, 3, 4), io.ktor.http.Headers.build {
                            append(HttpHeaders.ContentType, "image/png")
                            append(HttpHeaders.ContentDisposition, "filename=\"x.png\"")
                        })
                    }
                )
            )
        }
        assertEquals(HttpStatusCode.BadRequest, invalid.status)

        val oversized = client.post("/api/items/images") {
            header(HttpHeaders.Authorization, "Bearer $token")
            setBody(
                MultiPartFormDataContent(
                    formData {
                        append("image", ByteArray(10 * 1024 * 1024 + 1) { 0x7F }, io.ktor.http.Headers.build {
                            append(HttpHeaders.ContentType, "image/jpeg")
                            append(HttpHeaders.ContentDisposition, "filename=\"x.jpg\"")
                        })
                    }
                )
            )
        }
        assertEquals(HttpStatusCode.PayloadTooLarge, oversized.status)

        val traversal = client.get("/uploads/items/..%2F..%2Fapplication.conf")
        assertEquals(HttpStatusCode.NotFound, traversal.status)
    }

    private data class TestCtx(
        val sessions: MutableMap<String, Long>,
        val imageStorage: ImageStorageService
    )

    private fun testApp(block: suspend ApplicationTestBuilder.(TestCtx) -> Unit) = testApplication {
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
        val sessions = mutableMapOf<String, Long>()
        val sessionService = object : SessionService(SessionRepository()) {
            override fun isTokenValid(token: String): Boolean = sessions.containsKey(token.trim())
            override fun userIdForToken(token: String): Long? = sessions[token.trim()]
        }
        val imageStorage = ImageStorageService(createTempDirectory(prefix = "uploads-test").toString())
        val repo = FakeItemRepository()
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true })
        }
        application {
            val authService = AuthService(
                userRepository = UserRepository(),
                sessionService = sessionService,
                passwordResetTokenRepository = PasswordResetTokenRepository(),
                emailService = SmtpEmailService(false, null, 587, null, null, null, "test", true, false),
                resetBaseUrl = "http://localhost/reset-password",
                resetTokenTtlMinutes = 15
            )
            configureRouting(authService, sessionService, ItemService(repo, imageStorage), imageStorage, AdminService(AdminRepository()), UserRepository())
        }
        block(TestCtx(sessions, imageStorage))
    }

    private fun validFoundBody(
        title: String = "????? ?????",
        category: String = "ELECTRONICS",
        foundAt: String = Instant.now().minusSeconds(3600).toString(),
        custodyStatus: String = "WITH_FINDER",
        phone: String? = null,
        showPhone: Boolean = false,
        imageUrl: String? = null,
        draft: Boolean = false
    ): String {
        val phoneJson = if (phone == null) "null" else "\"$phone\""
        val imageJson = if (imageUrl == null) "null" else "\"$imageUrl\""
        return """
            {
              "type":"found",
              "title":"$title",
              "category":"$category",
              "description":"???",
              "foundAt":"$foundAt",
              "location":"???????",
              "custodyStatus":"$custodyStatus",
              "finderName":"????",
              "phone":$phoneJson,
              "showPhone":$showPhone,
              "imageUrl":$imageJson,
              "draft":$draft
            }
        """.trimIndent()
    }

    private fun pngBytes(): ByteArray = byteArrayOf(
        0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0
    )

    private class FakeItemRepository : ItemRepository() {
        private val items = linkedMapOf<String, ItemDto>()
        private var nextId = 1L
        private val storedOwners = mutableMapOf<String, Long>()

                override fun findAll(
            type: String?,
            query: String?,
            location: String?,
            category: String?,
            ownerId: Long?,
            requesterUserId: Long?,
            limit: Int,
            offset: Int,
            publicationStatus: String?,
            reviewStatus: String?,
            excludeDelivered: Boolean
        ): Pair<List<ItemDto>, Int> {
            var list = items.values.toList()
            if (!type.isNullOrBlank() && type != "all") list = list.filter { it.type == type }
            if (!category.isNullOrBlank()) list = list.filter { it.category == category }
            if (ownerId != null) list = list.filter { storedOwners[it.id] == ownerId }
            if (!publicationStatus.isNullOrBlank()) list = list.filter { it.publicationStatus == publicationStatus }
            if (!reviewStatus.isNullOrBlank()) list = list.filter { it.reviewStatus == reviewStatus }
            if (excludeDelivered) list = list.filter { it.deliveredAt == null }
            val total = list.size
            val page = list.drop(offset).take(limit).map { it.withViewer(requesterUserId) }
            return page to total
        }

        override fun findByKey(key: String, requesterUserId: Long?): ItemDto? = items[key]?.withViewer(requesterUserId)

        override fun createFound(
            ownerId: Long,
            title: String,
            description: String?,
            category: String?,
            location: String?,
            locationTags: String?,
            foundAt: Instant,
            contactInfo: String?,
            handoverOffice: String?,
            status: String,
            publicationStatus: String,
            publishedAt: Instant?,
            imageUrl: String?,
            finderName: String,
            phone: String?,
            showPhone: Boolean
        ): ItemDto {
            val id = "found-${nextId++}"
            val dto = ItemDto(
                id = id,
                type = "found",
                title = title,
                description = description,
                category = category,
                location = location,
                locationTags = locationTags?.split("|")?.filter { it.isNotBlank() } ?: emptyList(),
                date = foundAt.toString(),
                foundAt = foundAt.toString(),
                contactInfo = contactInfo,
                status = status,
                custodyStatus = status,
                handoverOffice = handoverOffice,
                finderName = finderName,
                phone = phone,
                showPhone = showPhone,
                imageUrl = imageUrl,
                isMine = true,
                createdAt = Instant.now().toString(),
                updatedAt = Instant.now().toString(),
                publishedAt = publishedAt?.toString(),
                publicationStatus = publicationStatus,
                ownerName = "Tester"
            )
            items[id] = dto.copy(isMine = false)
            storedOwners[id] = ownerId
            return dto
        }

        override fun updateFoundDraft(
            itemId: Long,
            ownerId: Long,
            title: String,
            description: String?,
            category: String?,
            location: String?,
            locationTags: String?,
            foundAt: Instant,
            contactInfo: String?,
            handoverOffice: String?,
            status: String,
            publicationStatus: String,
            publishedAt: Instant?,
            imageUrl: String?,
            finderName: String,
            phone: String?,
            showPhone: Boolean
        ): ItemDto? {
            val key = "found-$itemId"
            if (storedOwners[key] != ownerId) return null
            val existing = items[key] ?: return null
            val updated = existing.copy(
                title = title, description = description, category = category, location = location,
                locationTags = locationTags?.split("|")?.filter { it.isNotBlank() } ?: emptyList(),
                date = foundAt.toString(), foundAt = foundAt.toString(), contactInfo = contactInfo,
                status = status, custodyStatus = status, handoverOffice = handoverOffice,
                publicationStatus = publicationStatus, publishedAt = publishedAt?.toString() ?: existing.publishedAt,
                updatedAt = Instant.now().toString(), imageUrl = imageUrl, finderName = finderName, phone = phone, showPhone = showPhone
            )
            items[key] = updated
            return updated.withViewer(ownerId)
        }

        override fun publishFoundDraft(itemId: Long, ownerId: Long): ItemDto? {
            val key = "found-$itemId"
            if (storedOwners[key] != ownerId) return null
            val existing = items[key] ?: return null
            val updated = existing.copy(publicationStatus = "PUBLISHED", publishedAt = existing.publishedAt ?: Instant.now().toString(), updatedAt = Instant.now().toString())
            items[key] = updated
            return updated.withViewer(ownerId)
        }

        private fun ItemDto.withViewer(requesterUserId: Long?): ItemDto {
            val ownerId = storedOwners[id]
            val mine = requesterUserId != null && requesterUserId == ownerId
            val visiblePhone = if (showPhone && mine) phone else null
            return copy(isMine = mine, phone = visiblePhone)
        }
    }
}
