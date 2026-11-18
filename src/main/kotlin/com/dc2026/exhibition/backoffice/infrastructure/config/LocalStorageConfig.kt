package com.dc2026.exhibition.backoffice.infrastructure.config

import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Configuration
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer
import java.nio.file.Path

@ConfigurationProperties("storage.local")
data class LocalStorageProperties(
    val directory: String = "./uploads",
    val publicBaseUrl: String = "/api/images"
)

@Configuration
@EnableConfigurationProperties(LocalStorageProperties::class)
class LocalResourceConfig(private val properties: LocalStorageProperties) : WebMvcConfigurer {
    override fun addResourceHandlers(registry: ResourceHandlerRegistry) {
        val location = Path.of(properties.directory).toAbsolutePath().normalize().toUri().toString().trimEnd('/') + "/"
        registry.addResourceHandler("/api/images/**").addResourceLocations(location)
    }
}