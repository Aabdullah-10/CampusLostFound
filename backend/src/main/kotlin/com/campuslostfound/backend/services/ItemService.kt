package com.campuslostfound.backend.services

import com.campuslostfound.backend.models.CreateItemRequest
import com.campuslostfound.backend.models.ItemDto
import com.campuslostfound.backend.models.ItemFeedDto
import com.campuslostfound.backend.repositories.ItemRepository
import java.time.Instant
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException

class ItemValidationException(
    message: String,
    val fieldErrors: Map<String, String> = emptyMap()
) : Exception(message)
class ItemNotFoundException(message: String) : Exception(message)
class ItemForbiddenException(message: String) : Exception(message)

class ItemService(
    private val itemRepository: ItemRepository,
    private val imageStorageService: ImageStorageService
) {
    fun feed(
        type: String?,
        query: String?,
        location: String?,
        category: String?,
        ownerId: Long?,
        requesterUserId: Long?,
        limit: Int?,
        offset: Int?,
        publicationStatus: String? = "PUBLISHED"
    ): ItemFeedDto {
        val normalizedType = type?.trim()?.lowercase()?.takeIf { it.isNotBlank() } ?: "all"
        if (normalizedType !in setOf("all", "lost", "found")) {
            throw ItemValidationException("??? ?????? ??? ????")
        }
        val normalizedQuery = query?.trim()?.take(MAX_FILTER_LENGTH)
        val normalizedLocation = location?.trim()?.take(MAX_FILTER_LENGTH)
        val normalizedCategory = category?.trim()?.uppercase()?.takeIf { it.isNotBlank() }
        if (normalizedCategory != null && normalizedCategory !in ALLOWED_CATEGORIES) {
            throw ItemValidationException("????? ?????? ??? ????")
        }
        val resolvedLimit = limit ?: DEFAULT_LIMIT
        val resolvedOffset = offset ?: 0
        if (resolvedLimit !in 1..MAX_LIMIT) {
            throw ItemValidationException("??? ??????? ??? ????")
        }
        if (resolvedOffset < 0) {
            throw ItemValidationException("????? ??????? ??? ?????")
        }
        val normalizedStatus = publicationStatus?.trim()?.uppercase()?.takeIf { it.isNotBlank() }
        if (normalizedStatus != null && normalizedStatus !in setOf("PUBLISHED", "DRAFT")) {
            throw ItemValidationException("???? ????? ??? ?????")
        }
        val reviewStatus = if (ownerId != null && ownerId == requesterUserId) null else "approved"
        val excludeDelivered = reviewStatus == "approved"
        val (items, total) = itemRepository.findAll(
            type = normalizedType,
            query = normalizedQuery,
            location = normalizedLocation,
            category = normalizedCategory,
            ownerId = ownerId,
            requesterUserId = requesterUserId,
            limit = resolvedLimit,
            offset = resolvedOffset,
            publicationStatus = normalizedStatus,
            reviewStatus = reviewStatus,
            excludeDelivered = excludeDelivered
        )
        return ItemFeedDto(items = items, total = total, limit = resolvedLimit, offset = resolvedOffset)
    }

    fun detail(key: String, requesterUserId: Long?): ItemDto? = itemRepository.findByKey(key, requesterUserId)

    fun createFound(ownerId: Long, request: CreateItemRequest): ItemDto {
        val validated = validateFound(request)
        val now = Instant.now()
        return itemRepository.createFound(
            ownerId = ownerId,
            title = validated.title,
            description = validated.description,
            category = validated.category,
            location = validated.location,
            locationTags = validated.locationTags,
            foundAt = validated.foundAt,
            contactInfo = null,
            handoverOffice = validated.handoverOffice,
            status = validated.custodyStatus,
            publicationStatus = validated.publicationStatus,
            publishedAt = if (validated.publicationStatus == "PUBLISHED") now else null,
            imageUrl = validated.imageUrl,
            finderName = validated.finderName,
            phone = validated.phone,
            showPhone = validated.showPhone
        )
    }

    fun updateFound(ownerId: Long, key: String, request: CreateItemRequest): ItemDto {
        val (type, id) = parseKey(key)
        if (type != "found") throw ItemValidationException("??? ?????? ??? ????")
        val existing = itemRepository.findByKey(key, ownerId) ?: throw ItemNotFoundException("?????? ??? ?????")
        if (!existing.isMine) throw ItemForbiddenException("??? ???? ?? ?????? ??? ??????")
        if (existing.publicationStatus == "PUBLISHED") throw ItemValidationException("?? ???? ????? ???? ?????")
        val validated = validateFound(request)
        val publishedAt = if (validated.publicationStatus == "PUBLISHED") Instant.now() else null
        return itemRepository.updateFoundDraft(
            itemId = id,
            ownerId = ownerId,
            title = validated.title,
            description = validated.description,
            category = validated.category,
            location = validated.location,
            locationTags = validated.locationTags,
            foundAt = validated.foundAt,
            contactInfo = null,
            handoverOffice = validated.handoverOffice,
            status = validated.custodyStatus,
            publicationStatus = validated.publicationStatus,
            publishedAt = publishedAt,
            imageUrl = validated.imageUrl,
            finderName = validated.finderName,
            phone = validated.phone,
            showPhone = validated.showPhone
        ) ?: throw ItemNotFoundException("?????? ??? ?????")
    }

    fun publishFound(ownerId: Long, key: String): ItemDto {
        val (type, id) = parseKey(key)
        if (type != "found") throw ItemValidationException("نوع العنصر غير صالح")
        val existing = itemRepository.findByKey(key, ownerId) ?: throw ItemNotFoundException("العنصر غير موجود")
        if (!existing.isMine) throw ItemForbiddenException("غير مسموح لك بنشر هذا العنصر")
        if (existing.publicationStatus == "PUBLISHED") return existing
        val errors = linkedMapOf<String, String>()
        if (existing.title.isBlank()) errors["title"] = "يرجى إدخال اسم الحاجة"
        if (existing.category.isNullOrBlank()) errors["category"] = "يرجى اختيار التصنيف"
        if (existing.foundAt.isNullOrBlank() && existing.date.isNullOrBlank()) errors["foundAt"] = "يرجى تحديد تاريخ ووقت العثور"
        if (existing.location.isNullOrBlank()) errors["location"] = "يرجى إدخال مكان العثور على الحاجة"
        if (existing.custodyStatus.isNullOrBlank()) errors["custodyStatus"] = "يرجى تحديد مكان تسليم الغرض"
        if (existing.custodyStatus == "AT_SECURITY" && existing.handoverOffice.isNullOrBlank()) errors["handoverOffice"] = "يرجى تحديد مكتب/مكان التسليم"
        if (existing.finderName.isNullOrBlank()) errors["finderName"] = "يرجى إدخال اسم الشخص الذي وجد الحاجة"
        if (existing.imageUrl.isNullOrBlank()) errors["imageUrl"] = "يرجى إضافة صورة للحاجة قبل النشر"
        if (errors.isNotEmpty()) throw ItemValidationException("بيانات النشر غير مكتملة", errors)
        return itemRepository.publishFoundDraft(id, ownerId) ?: throw ItemNotFoundException("العنصر غير موجود")
    }

    fun myDrafts(ownerId: Long): ItemFeedDto = feed(
        type = "found",
        query = null,
        location = null,
        category = null,
        ownerId = ownerId,
        requesterUserId = ownerId,
        limit = MAX_LIMIT,
        offset = 0,
        publicationStatus = "DRAFT"
    )

    private fun parseKey(key: String): Pair<String, Long> {
        val parts = key.split("-", limit = 2)
        if (parts.size != 2) throw ItemValidationException("???? ?????? ??? ????")
        val type = parts[0].lowercase()
        val id = parts[1].toLongOrNull() ?: throw ItemValidationException("???? ?????? ??? ????")
        return type to id
    }

    private data class ValidatedFound(
        val title: String,
        val description: String?,
        val category: String,
        val location: String,
        val locationTags: String?,
        val foundAt: Instant,
        val custodyStatus: String,
        val handoverOffice: String?,
        val finderName: String,
        val phone: String?,
        val showPhone: Boolean,
        val imageUrl: String?,
        val publicationStatus: String
    )

    private fun validateFound(request: CreateItemRequest): ValidatedFound {
        val errors = linkedMapOf<String, String>()

        val type = sanitize(request.type).lowercase()
        if (type != "found") errors["type"] = "??? ?????? ??? ????"

        val title = sanitize(request.title)
        if (title.length < 2 || title.length > 100) errors["title"] = "???? ????? ??? ?????? (?? 2 ??? 100 ???)"

        val category = sanitize(request.category.orEmpty()).uppercase()
        if (category !in ALLOWED_CATEGORIES) errors["category"] = "???? ?????? ????? ????"

        val description = sanitize(request.description).takeIf { it.isNotBlank() }
        if (description != null && description.length > 1000) errors["description"] = "????? ???? ????"

        val foundAt = parseFoundAt(request.foundAt, errors)

        val location = sanitize(request.location)
        if (location.isBlank()) errors["location"] = "???? ????? ???? ?????? ??? ??????"
        else if (location.length > 150) errors["location"] = "?????? ???? ????"

        val tags = request.locationTags.map { sanitize(it) }.filter { it.isNotBlank() }.distinct().take(10)
        if (tags.any { it.length > 50 }) errors["locationTags"] = "??? ?????? ???? ????"
        val locationTags = tags.takeIf { it.isNotEmpty() }?.joinToString("|")

        val custodyStatus = sanitize(request.custodyStatus.orEmpty()).uppercase()
        if (custodyStatus !in ALLOWED_CUSTODY) errors["custodyStatus"] = "???? ????? ???? ????? ?????"

        val handoverOffice = sanitize(request.handoverOffice).takeIf { it.isNotBlank() }
        if (custodyStatus == "AT_SECURITY") {
            if (handoverOffice.isNullOrBlank()) errors["handoverOffice"] = "???? ????? ????/???? ???????"
            else if (handoverOffice.length > 200) errors["handoverOffice"] = "???? ??????? ???? ????"
        }

        val finderName = sanitize(request.finderName)
        if (finderName.length < 2 || finderName.length > 80) errors["finderName"] = "???? ????? ??? ????? ???? ??? ??????"

        var phone = sanitize(request.phone).takeIf { it.isNotBlank() }
        if (phone != null && !PHONE_REGEX.matches(phone)) errors["phone"] = "???? ????? ??? ???? ???? ????"
        val showPhone = if (phone == null) false else request.showPhone

        val imageUrl = sanitize(request.imageUrl).takeIf { it.isNotBlank() }
        if (imageUrl != null) {
            if (!imageUrl.startsWith("/uploads/items/") || !imageStorageService.existsByPublicUrl(imageUrl)) {
                errors["imageUrl"] = "???? ?????? ??? ????"
            }
        }

        val publicationStatus = if (request.draft) "DRAFT" else "PUBLISHED"
        if (publicationStatus == "PUBLISHED") {
            if (imageUrl.isNullOrBlank()) errors["imageUrl"] = "يرجى إضافة صورة للحاجة قبل النشر"
        }

        if (errors.isNotEmpty()) {
            throw ItemValidationException("???? ?????? ?? ???????? ???????", errors)
        }

        return ValidatedFound(
            title = title,
            description = description,
            category = category,
            location = location,
            locationTags = locationTags,
            foundAt = foundAt!!,
            custodyStatus = custodyStatus,
            handoverOffice = if (custodyStatus == "AT_SECURITY") handoverOffice else null,
            finderName = finderName,
            phone = phone,
            showPhone = showPhone,
            imageUrl = imageUrl,
            publicationStatus = publicationStatus
        )
    }

    private fun parseFoundAt(value: String?, errors: MutableMap<String, String>): Instant? {
        val raw = sanitize(value)
        if (raw.isBlank()) {
            errors["foundAt"] = "???? ????? ????? ???? ??????"
            return null
        }
        val instant = try {
            OffsetDateTime.parse(raw).toInstant()
        } catch (_: DateTimeParseException) {
            errors["foundAt"] = "???? ??????? ??? ?????"
            return null
        }
        val now = Instant.now()
        if (instant.isAfter(now.plusSeconds(60))) {
            errors["foundAt"] = "?? ???? ?? ???? ????? ?????? ?? ????????"
            return null
        }
        if (instant.isBefore(now.minusSeconds(365L * 24 * 60 * 60))) {
            errors["foundAt"] = "????? ?????? ???? ????"
            return null
        }
        return instant
    }

    private fun sanitize(value: String?): String {
        if (value == null) return ""
        return value.replace(Regex("[\\p{Cntrl}]"), " ").trim()
    }

    private companion object {
        const val DEFAULT_LIMIT = 20
        const val MAX_LIMIT = 50
        const val MAX_FILTER_LENGTH = 120
        val PHONE_REGEX = Regex("^01[0125][0-9]{8}$")
        val ALLOWED_CATEGORIES = setOf(
            "ELECTRONICS",
            "CARDS_IDS",
            "WALLETS_MONEY",
            "KEYS",
            "BAGS_CLOTHES",
            "DOCUMENTS_BOOKS",
            "OTHER"
        )
        val ALLOWED_CUSTODY = setOf("AT_SECURITY", "WITH_FINDER")
    }
}
