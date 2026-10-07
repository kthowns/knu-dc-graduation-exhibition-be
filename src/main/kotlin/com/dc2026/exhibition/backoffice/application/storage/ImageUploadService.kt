package com.dc2026.exhibition.backoffice.application.storage

import org.springframework.stereotype.Service
import java.io.ByteArrayInputStream
import javax.imageio.ImageIO

@Service
class ImageUploadService(private val storage: ImageStorage) {
    fun upload(bytes: ByteArray): StoredImage {
        require(bytes.isNotEmpty() && bytes.size <= 5 * 1024 * 1024) { "이미지는 5MB 이하로 업로드해주세요." }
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
        return storage.store(image)
    }
}
