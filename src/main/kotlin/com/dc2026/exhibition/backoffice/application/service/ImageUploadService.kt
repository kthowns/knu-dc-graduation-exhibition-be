package com.dc2026.exhibition.backoffice.application.service

import org.springframework.stereotype.Service
import java.io.ByteArrayInputStream
import javax.imageio.ImageIO
import org.slf4j.LoggerFactory
import com.dc2026.exhibition.backoffice.application.port.ImageStorage
import com.dc2026.exhibition.backoffice.application.port.ImageFile
import com.dc2026.exhibition.backoffice.application.port.StoredImage

@Service
class ImageUploadService(private val storage: ImageStorage, private val audits: ImageUploadAuditService) {
    private val log = LoggerFactory.getLogger(javaClass)
    fun upload(bytes: ByteArray): StoredImage {
        require(bytes.isNotEmpty() && bytes.size <= 8 * 1024 * 1024) { "이미지는 8MB 이하로 업로드해주세요." }
        val image = ImageIO.createImageInputStream(ByteArrayInputStream(bytes)).use { input ->
            val readers = ImageIO.getImageReaders(input)
            require(readers.hasNext()) { "JPEG, PNG, GIF 이미지만 업로드할 수 있습니다." }
            val reader = readers.next()
            try {
                reader.input = input
                val format = reader.formatName.lowercase()
                val extension = when (format) {
                    "jpeg", "jpg" -> "jpg"
                    "png", "gif" -> format
                    else -> throw IllegalArgumentException("JPEG, PNG, GIF 이미지만 업로드할 수 있습니다.")
                }
                require(reader.getWidth(0).toLong() * reader.getHeight(0) <= 25_000_000) {
                    "이미지는 2,500만 픽셀 이하로 업로드해주세요."
                }
                reader.read(0) ?: throw IllegalArgumentException("이미지 파일을 읽을 수 없습니다.")
                ImageFile(bytes, extension, if (extension == "jpg") "image/jpeg" else "image/$extension")
            } finally {
                reader.dispose()
            }
        }
        val stored = try { storage.store(image) } catch (e: Exception) {
            log.error("Image file storage failed", e)
            throw ImageUploadFailedException(e)
        }
        try {
            audits.record(stored, image)
        } catch (e: Exception) {
            log.error("Image upload audit failed: url={}", stored.url, e)
            try { storage.delete(stored) } catch (cleanup: Exception) {
                log.error("Compensating image deletion failed: url={}", stored.url, cleanup)
                e.addSuppressed(cleanup)
            }
            throw ImageUploadFailedException(e)
        }
        return stored
    }
}

class ImageUploadFailedException(cause: Throwable) : RuntimeException("이미지 업로드에 실패했습니다. 다시 시도해주세요.", cause)
