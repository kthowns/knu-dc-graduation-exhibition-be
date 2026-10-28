package com.dc2026.exhibition.backoffice.infrastructure.storage

import com.dc2026.exhibition.backoffice.application.storage.ImageFile
import com.dc2026.exhibition.backoffice.application.storage.ImageStorage
import com.dc2026.exhibition.backoffice.application.storage.StoredImage
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Configuration
import org.springframework.stereotype.Component
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.util.UUID
import java.nio.file.FileAlreadyExistsException
import org.slf4j.LoggerFactory

@ConfigurationProperties("storage.local")
data class LocalStorageProperties(
    val directory: String = "./uploads",
    val publicBaseUrl: String = "/api/images"
)

@Component
class LocalImageStorage(private val properties: LocalStorageProperties) : ImageStorage {
    private val log = LoggerFactory.getLogger(javaClass)
    override fun store(image: ImageFile): StoredImage {
        require(image.extension in setOf("jpg", "png", "gif"))
        val directory = Path.of(properties.directory).toAbsolutePath().normalize()
        Files.createDirectories(directory)
        val name = "${UUID.randomUUID()}.${image.extension}"
        val file = directory.resolve(name)
        try {
            Files.write(file, image.bytes, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)
        } catch (e: Exception) {
            if (e !is FileAlreadyExistsException) try { Files.deleteIfExists(file) } catch (cleanup: Exception) {
                log.error("Partial image file deletion failed: file={}", file, cleanup)
                e.addSuppressed(cleanup)
            }
            throw e
        }
        return StoredImage("${properties.publicBaseUrl.trimEnd('/')}/$name")
    }

    override fun delete(image: StoredImage) {
        val prefix = properties.publicBaseUrl.trimEnd('/') + "/"
        require(image.url.startsWith(prefix)) { "이미지가 이 저장소에 속하지 않습니다." }
        val name = image.url.removePrefix(prefix)
        require(Regex("[0-9a-f-]{36}\\.(jpg|png|gif)").matches(name)) { "잘못된 저장 파일 이름입니다." }
        UUID.fromString(name.substringBeforeLast('.'))
        Files.deleteIfExists(Path.of(properties.directory).toAbsolutePath().normalize().resolve(name))
    }
}

@Configuration
@EnableConfigurationProperties(LocalStorageProperties::class)
class LocalImageResourceConfig(private val properties: LocalStorageProperties) : WebMvcConfigurer {
    override fun addResourceHandlers(registry: ResourceHandlerRegistry) {
        val location = Path.of(properties.directory).toAbsolutePath().normalize().toUri().toString().trimEnd('/') + "/"
        registry.addResourceHandler("/api/images/**").addResourceLocations(location)
    }
}
