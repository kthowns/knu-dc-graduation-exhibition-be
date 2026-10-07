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

@ConfigurationProperties("storage.local")
data class LocalStorageProperties(
    val directory: String = "./uploads",
    val publicBaseUrl: String = "/images"
)

@Component
class LocalImageStorage(private val properties: LocalStorageProperties) : ImageStorage {
    override fun store(image: ImageFile): StoredImage {
        require(image.extension in setOf("jpg", "png", "gif"))
        val directory = Path.of(properties.directory).toAbsolutePath().normalize()
        Files.createDirectories(directory)
        val name = "${UUID.randomUUID()}.${image.extension}"
        Files.write(directory.resolve(name), image.bytes, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)
        return StoredImage("${properties.publicBaseUrl.trimEnd('/')}/$name")
    }
}

@Configuration
@EnableConfigurationProperties(LocalStorageProperties::class)
class LocalImageResourceConfig(private val properties: LocalStorageProperties) : WebMvcConfigurer {
    override fun addResourceHandlers(registry: ResourceHandlerRegistry) {
        val location = Path.of(properties.directory).toAbsolutePath().normalize().toUri().toString().trimEnd('/') + "/"
        registry.addResourceHandler("/images/**").addResourceLocations(location)
    }
}
