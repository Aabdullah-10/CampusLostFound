package com.campuslostfound.backend.services

import com.campuslostfound.backend.models.AdminDeliveryRequest
import com.campuslostfound.backend.models.AdminItemDto
import com.campuslostfound.backend.models.AdminItemListDto
import com.campuslostfound.backend.models.AdminLookupDto
import com.campuslostfound.backend.models.AdminLookupOptionDto
import com.campuslostfound.backend.models.AdminRejectRequest
import com.campuslostfound.backend.models.AdminReportDto
import com.campuslostfound.backend.models.AdminReportListDto
import com.campuslostfound.backend.models.AdminStatsDto
import com.campuslostfound.backend.models.CreateItemRequest
import com.campuslostfound.backend.repositories.AdminMutationResult
import com.campuslostfound.backend.repositories.AdminRepository
import java.time.Instant
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException

class AdminValidationException(
    message: String,
    val fieldErrors: Map<String, String> = emptyMap()
) : Exception(message)

class AdminNotFoundException(message: String) : Exception(message)
class AdminConflictException(message: String) : Exception(message)

class AdminService(private val adminRepository: AdminRepository) {
    fun stats(): AdminStatsDto = adminRepository.stats()

    fun reports(status: String?, q: String?, page: Int?, limit: Int?): AdminReportListDto {
        val normalizedStatus = normalizeStatus(status)
        val (resolvedPage, resolvedLimit) = resolvePaging(page, limit)
        return adminRepository.reports(
            status = normalizedStatus,
            query = normalizeQuery(q),
            limit = resolvedLimit,
            offset = (resolvedPage - 1) * resolvedLimit
        )
    }

    fun report(reportId: Long): AdminReportDto =
        adminRepository.report(reportId) ?: throw AdminNotFoundException("البلاغ غير موجود")

    fun approveReport(reportId: Long, adminId: Long): AdminReportDto {
        val result = adminRepository.approveReport(reportId, adminId)
        return when (result) {
            AdminMutationResult.SUCCESS -> report(reportId)
            AdminMutationResult.NOT_FOUND -> throw AdminNotFoundException("البلاغ غير موجود")
            AdminMutationResult.INVALID_STATE -> throw AdminConflictException("يمكن مراجعة البلاغات المعلقة فقط")
        }
    }

    fun rejectReport(reportId: Long, adminId: Long, request: AdminRejectRequest): AdminReportDto {
        val reason = sanitize(request.reason)
        val errors = linkedMapOf<String, String>()
        if (reason.isBlank()) errors["reason"] = "يرجى إدخال سبب الرفض"
        else if (reason.length > 500) errors["reason"] = "سبب الرفض طويل جدًا"
        if (errors.isNotEmpty()) throw AdminValidationException("بيانات الرفض غير صالحة", errors)
        val result = adminRepository.rejectReport(reportId, adminId, reason)
        return when (result) {
            AdminMutationResult.SUCCESS -> report(reportId)
            AdminMutationResult.NOT_FOUND -> throw AdminNotFoundException("البلاغ غير موجود")
            AdminMutationResult.INVALID_STATE -> throw AdminConflictException("يمكن مراجعة البلاغات المعلقة فقط")
        }
    }

    fun items(status: String?, q: String?, page: Int?, limit: Int?): AdminItemListDto {
        val normalizedStatus = normalizeStatus(status)
        val (resolvedPage, resolvedLimit) = resolvePaging(page, limit)
        return adminRepository.items(
            status = normalizedStatus,
            query = normalizeQuery(q),
            limit = resolvedLimit,
            offset = (resolvedPage - 1) * resolvedLimit
        )
    }

    fun item(key: String): AdminItemDto =
        adminRepository.item(key) ?: throw AdminNotFoundException("العنصر غير موجود")

    fun deliverItem(key: String, adminId: Long, request: AdminDeliveryRequest): AdminItemDto {
        val claimantName = sanitize(request.claimantName)
        val claimantId = sanitize(request.claimantId)
        val note = sanitize(request.note).takeIf { it.isNotBlank() }
        val errors = linkedMapOf<String, String>()
        if (claimantName.isBlank()) errors["claimantName"] = "يرجى إدخال اسم المستلم"
        else if (claimantName.length > 120) errors["claimantName"] = "اسم المستلم طويل جدًا"
        if (claimantId.isBlank()) errors["claimantId"] = "يرجى إدخال رقم هوية المستلم"
        else if (claimantId.length > 100) errors["claimantId"] = "رقم هوية المستلم طويل جدًا"
        if (note != null && note.length > 500) errors["note"] = "ملاحظة التسليم طويلة جدًا"
        if (errors.isNotEmpty()) throw AdminValidationException("بيانات التسليم غير صالحة", errors)

        val result = adminRepository.deliverItem(key, adminId, claimantName, claimantId, note)
        return when (result) {
            AdminMutationResult.SUCCESS -> item(key)
            AdminMutationResult.NOT_FOUND -> throw AdminNotFoundException("العنصر غير موجود")
            AdminMutationResult.INVALID_STATE -> throw AdminConflictException("يجب أن يكون العنصر معتمدًا وغير مُسلّم")
        }
    }

    fun updateItem(key: String, request: CreateItemRequest): AdminItemDto {
        val existing = item(key)
        val errors = linkedMapOf<String, String>()

        val title = sanitize(request.title)
        if (title.isBlank() || title.length > 150) errors["title"] = "يرجى إدخال اسم صالح للحاجة"

        val category = sanitize(request.category).uppercase()
        if (category.isBlank()) errors["category"] = "يرجى اختيار التصنيف"
        else if (category !in ALLOWED_CATEGORIES) errors["category"] = "التصنيف غير صالح"

        val description = sanitize(request.description).takeIf { it.isNotBlank() }
        if (description != null && description.length > 1000) errors["description"] = "الوصف طويل جدًا"

        val foundAt = resolveDate(sanitize(request.foundAt), existing.date, errors)
        val location = sanitize(request.location).takeIf { it.isNotBlank() }
        val tags = request.locationTags.map { sanitize(it) }.filter { it.isNotBlank() }.distinct().take(10)
        if (tags.any { it.length > 50 }) errors["locationTags"] = "وسم المكان طويل جدًا"
        val locationTags = tags.takeIf { it.isNotEmpty() }?.joinToString("|")

        val providedStatus = sanitize(request.custodyStatus).uppercase()
        val foundStatus = providedStatus.ifBlank { existing.custodyStatus?.uppercase().orEmpty() }.ifBlank { "WITH_FINDER" }
        val lostStatus = providedStatus.ifBlank { existing.custodyStatus?.uppercase().orEmpty() }.ifBlank { "OPEN" }

        val handoverOffice = sanitize(request.handoverOffice).takeIf { it.isNotBlank() }
        val imageUrl = sanitize(request.imageUrl).takeIf { it.isNotBlank() } ?: existing.imageUrl
        val finderName = sanitize(request.finderName).takeIf { it.isNotBlank() } ?: existing.finderName.orEmpty()
        val phone = sanitize(request.phone).takeIf { it.isNotBlank() } ?: existing.phone
        val publicationStatus = if (request.draft) "DRAFT" else "PUBLISHED"
        val publishedAt = if (publicationStatus == "DRAFT") null else existing.publishedAt?.let { parseInstant(it) } ?: Instant.now()

        if (errors.isNotEmpty()) throw AdminValidationException("بيانات العنصر غير صالحة", errors)
        if (foundAt == null) throw AdminValidationException("بيانات العنصر غير صالحة", errors)

        val updated = when (existing.type) {
            "found" -> adminRepository.updateFoundItem(
                itemId = keyId(existing.id, "found"),
                title = title,
                description = description,
                category = category,
                location = location,
                locationTags = locationTags,
                foundAt = foundAt,
                status = foundStatus,
                handoverOffice = handoverOffice,
                imageUrl = imageUrl,
                finderName = finderName,
                phone = phone,
                showPhone = request.showPhone,
                publicationStatus = publicationStatus,
                publishedAt = publishedAt
            )
            "lost" -> adminRepository.updateLostItem(
                itemId = keyId(existing.id, "lost"),
                title = title,
                description = description,
                category = category,
                location = location,
                lostDate = foundAt,
                status = lostStatus
            )
            else -> throw AdminNotFoundException("العنصر غير موجود")
        }
        if (!updated) throw AdminNotFoundException("العنصر غير موجود")
        return item(key)
    }

    fun deleteItem(key: String) {
        if (!adminRepository.deleteItem(key)) throw AdminNotFoundException("العنصر غير موجود")
    }

    fun lookups(): AdminLookupDto = AdminLookupDto(
        categories = listOf(
            AdminLookupOptionDto("ELECTRONICS", "إلكترونيات"),
            AdminLookupOptionDto("CARDS_IDS", "بطاقات وهويات"),
            AdminLookupOptionDto("WALLETS_MONEY", "محافظ وأموال"),
            AdminLookupOptionDto("KEYS", "مفاتيح"),
            AdminLookupOptionDto("BAGS_CLOTHES", "حقائب وملابس"),
            AdminLookupOptionDto("DOCUMENTS_BOOKS", "وثائق وكتب"),
            AdminLookupOptionDto("OTHER", "أخرى")
        ),
        locations = listOf(
            AdminLookupOptionDto("BUILDING_A", "المبنى أ"),
            AdminLookupOptionDto("LIBRARY", "المكتبة"),
            AdminLookupOptionDto("CAFETERIA", "الكافتيريا"),
            AdminLookupOptionDto("HALL", "القاعة"),
            AdminLookupOptionDto("LABS", "المعامل")
        )
    )

    private fun normalizeStatus(status: String?): String {
        val normalized = status?.trim()?.lowercase()?.takeIf { it.isNotBlank() } ?: "all"
        if (normalized !in setOf("pending", "approved", "rejected", "delivered", "all")) {
            throw AdminValidationException("حالة المراجعة غير صالحة", mapOf("status" to "الحالات المسموح بها: pending, approved, rejected, delivered, all"))
        }
        return normalized
    }

    private fun normalizeQuery(q: String?): String? = q?.trim()?.take(MAX_FILTER_LENGTH)?.takeIf { it.isNotBlank() }

    private fun resolvePaging(page: Int?, limit: Int?): Pair<Int, Int> {
        val resolvedPage = page ?: 1
        val resolvedLimit = limit ?: DEFAULT_LIMIT
        val errors = linkedMapOf<String, String>()
        if (resolvedPage < 1) errors["page"] = "رقم الصفحة يجب أن يكون 1 أو أكثر"
        if (resolvedLimit !in 1..MAX_LIMIT) errors["limit"] = "عدد العناصر في الصفحة يجب أن يكون بين 1 و50"
        if (errors.isNotEmpty()) throw AdminValidationException("معايير الصفحة غير صالحة", errors)
        return resolvedPage to resolvedLimit
    }

    private fun resolveDate(raw: String?, existingDate: String?, errors: MutableMap<String, String>): Instant? {
        if (!raw.isNullOrBlank()) {
            return parseInstant(raw) ?: run {
                errors["foundAt"] = "صيغة التاريخ غير صالحة"
                null
            }
        }
        if (existingDate.isNullOrBlank()) {
            errors["foundAt"] = "يرجى تحديد التاريخ"
            return null
        }
        return parseInstant(existingDate) ?: run {
            errors["foundAt"] = "صيغة التاريخ غير صالحة"
            null
        }
    }

    private fun parseInstant(value: String): Instant? =
        try {
            OffsetDateTime.parse(value).toInstant()
        } catch (_: DateTimeParseException) {
            try {
                Instant.parse(value)
            } catch (_: DateTimeParseException) {
                null
            }
        }

    private fun keyId(key: String, type: String): Long =
        key.substringAfter("$type-", "").toLongOrNull() ?: throw AdminNotFoundException("العنصر غير موجود")

    private fun sanitize(value: String?): String =
        value?.replace(Regex("[\\p{Cntrl}]"), " ")?.trim() ?: ""

    private companion object {
        const val DEFAULT_LIMIT = 20
        const val MAX_LIMIT = 50
        const val MAX_FILTER_LENGTH = 120
        val ALLOWED_CATEGORIES = setOf(
            "ELECTRONICS",
            "CARDS_IDS",
            "WALLETS_MONEY",
            "KEYS",
            "BAGS_CLOTHES",
            "DOCUMENTS_BOOKS",
            "OTHER"
        )
    }
}
