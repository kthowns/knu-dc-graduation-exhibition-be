package com.dc2026.exhibition.backoffice.application.service

import com.dc2026.exhibition.backoffice.application.port.ImageFile
import com.dc2026.exhibition.backoffice.application.port.LocalStorageClient
import com.dc2026.exhibition.backoffice.application.port.R2StorageClient
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import java.io.ByteArrayInputStream
import javax.imageio.ImageIO

@Service
class ImageUploadService(
    private val localStorage: LocalStorageClient,
    private val audits: ImageUploadAuditService,
    private val r2Storage: R2StorageClient? = null
) {
    private val log = LoggerFactory.getLogger(javaClass)

    fun upload(bytes: ByteArray): String {
        val image = readImage(bytes)
        var localUrl: String? = null

        try {
            val url = localStorage.store(image)
            localUrl = url
            r2Storage?.store(image)
            audits.record(url, image)
            return url
        } catch (failure: Exception) {
            log.error("Image upload failed: key={}", image.fileKey, failure)
            if (localUrl != null) {
                cleanUpUpload(localUrl, image.fileKey, failure)
            }
            throw ImageUploadFailedException(failure)
        }
    }

    private fun readImage(bytes: ByteArray): ImageFile {
        require(bytes.isNotEmpty() && bytes.size <= 8 * 1024 * 1024) { "이미지는 8MB 이하로 업로드해주세요." }
        return ImageIO.createImageInputStream(ByteArrayInputStream(bytes)).use { input ->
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
    }

    private fun cleanUpUpload(url: String, fileKey: String, failure: Exception) {
        if (r2Storage != null) {
            attemptCleanup("R2", fileKey, failure) { r2Storage.delete(fileKey) }
        }
        attemptCleanup("local", fileKey, failure) { localStorage.delete(url) }
    }

    private fun attemptCleanup(storage: String, fileKey: String, originalFailure: Exception, cleanup: () -> Unit) {
        try {
            cleanup()
        } catch (cleanupFailure: Exception) {
            originalFailure.addSuppressed(cleanupFailure)
            log.error("Image upload cleanup failed: storage={}, key={}", storage, fileKey, cleanupFailure)
        }
    }
}

class ImageUploadFailedException(cause: Throwable) : RuntimeException("이미지 업로드에 실패했습니다. 다시 시도해주세요.", cause)
