package com.campuslostfound.backend.services

import java.io.File
import java.nio.file.Files
import java.util.UUID

class ImageStorageException(val statusCode: Int, override val message: String) : Exception(message)

class ImageStorageService(private val uploadsDirPath: String) {
    private val uploadsDir: File = File(uploadsDirPath).apply { mkdirs() }

    fun save(bytes: ByteArray, contentType: String?): String {
        if (bytes.isEmpty()) throw ImageStorageException(400, "الرجاء اختيار صورة صالحة")
        if (bytes.size > MAX_IMAGE_BYTES) {
            throw ImageStorageException(413, "حجم الصورة كبير جداً. الحد الأقصى 10 ميجابايت")
        }
        val extension = detectExtension(bytes, contentType)
            ?: throw ImageStorageException(400, "نوع الصورة غير مدعوم. يسمح فقط بـ JPEG أو PNG")
        val name = "${UUID.randomUUID()}.$extension"
        val target = File(uploadsDir, name)
        Files.write(target.toPath(), bytes)
        return "/uploads/items/$name"
    }

    fun resolvePublicFile(fileName: String): File? {
        if (!FILE_NAME_REGEX.matches(fileName)) return null
        val file = File(uploadsDir, fileName)
        if (!file.exists() || !file.isFile) return null
        val root = uploadsDir.canonicalFile.toPath()
        val candidate = file.canonicalFile.toPath()
        if (!candidate.startsWith(root)) return null
        return file
    }

    fun existsByPublicUrl(imageUrl: String): Boolean {
        val name = imageUrl.removePrefix("/uploads/items/")
        if (name == imageUrl) return false
        return resolvePublicFile(name) != null
    }

    fun uploadsDirectory(): File = uploadsDir

    private fun detectExtension(bytes: ByteArray, contentType: String?): String? {
        val isJpeg = bytes.size >= 3 &&
            bytes[0] == 0xFF.toByte() &&
            bytes[1] == 0xD8.toByte() &&
            bytes[2] == 0xFF.toByte()
        if (isJpeg) {
            if (contentType == null || contentType.equals("image/jpeg", true) || contentType.equals("image/jpg", true)) {
                return "jpg"
            }
            return "jpg"
        }
        val isPng = bytes.size >= 8 &&
            bytes[0] == 0x89.toByte() &&
            bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() &&
            bytes[3] == 0x47.toByte() &&
            bytes[4] == 0x0D.toByte() &&
            bytes[5] == 0x0A.toByte() &&
            bytes[6] == 0x1A.toByte() &&
            bytes[7] == 0x0A.toByte()
        if (isPng) {
            if (contentType == null || contentType.equals("image/png", true)) {
                return "png"
            }
            return "png"
        }
        return null
    }

    companion object {
        const val MAX_IMAGE_BYTES: Int = 10 * 1024 * 1024
        val FILE_NAME_REGEX = Regex("^[a-fA-F0-9\\-]{36}\\.(jpg|png)$")
    }
}
