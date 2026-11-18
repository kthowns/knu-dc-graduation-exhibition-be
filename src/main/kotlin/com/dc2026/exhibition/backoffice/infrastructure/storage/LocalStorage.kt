package com.dc2026.exhibition.backoffice.infrastructure.storage

import com.dc2026.exhibition.backoffice.application.port.ImageFile
import com.dc2026.exhibition.backoffice.application.port.LocalStorageClient
import com.dc2026.exhibition.backoffice.infrastructure.config.LocalStorageProperties
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.util.UUID

@Component
class LocalStorage(private val properties: LocalStorageProperties) : LocalStorageClient {
    private val log = LoggerFactory.getLogger(javaClass)
    override fun store(image: ImageFile): String {
        require(image.extension in setOf("jpg", "png", "gif"))
        val directory = Path.of(properties.directory).toAbsolutePath().normalize()
        Files.createDirectories(directory)
        val name = image.fileKey
        require(Regex("[0-9a-f-]{36}\\.(jpg|png|gif)").matches(name)) { "잘못된 이미지 파일 키입니다." }
        val file = directory.resolve(name)
        try {
            Files.write(file, image.bytes, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)
        } catch (e: Exception) {
            if (e !is FileAlreadyExistsException) try {
                Files.deleteIfExists(file)
            } catch (cleanup: Exception) {
                log.error("Partial image file deletion failed: file={}", file, cleanup)
                e.addSuppressed(cleanup)
            }
            throw e
        }
        return "${properties.publicBaseUrl.trimEnd('/')}/$name"
    }

    override fun delete(url: String) {
        val prefix = properties.publicBaseUrl.trimEnd('/') + "/"
        require(url.startsWith(prefix)) { "이미지가 이 저장소에 속하지 않습니다." }
        val name = url.removePrefix(prefix)
        require(Regex("[0-9a-f-]{36}\\.(jpg|png|gif)").matches(name)) { "잘못된 저장 파일 이름입니다." }
        UUID.fromString(name.substringBeforeLast('.'))
        Files.deleteIfExists(Path.of(properties.directory).toAbsolutePath().normalize().resolve(name))
    }
}
