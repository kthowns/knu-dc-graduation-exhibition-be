package com.dc2026.exhibition.backoffice.infrastructure.config

import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider
import software.amazon.awssdk.regions.Region
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.S3Configuration
import java.net.URI

@ConfigurationProperties("storage.r2")
data class R2StorageProperties(
    val endpoint: String = "",
    val bucket: String = "",
    val accessKeyId: String = "",
    val secretAccessKey: String = ""
)

@Configuration
@EnableConfigurationProperties(R2StorageProperties::class)
class R2StorageConfig {
    @Bean
    fun r2S3Client(properties: R2StorageProperties): S3Client {
        require(properties.endpoint.isNotBlank()) { "R2 endpoint is required when dual-write is enabled." }
        require(properties.bucket.isNotBlank()) { "R2 bucket is required when dual-write is enabled." }
        require(properties.accessKeyId.isNotBlank()) { "R2 access key is required when dual-write is enabled." }
        require(properties.secretAccessKey.isNotBlank()) { "R2 secret key is required when dual-write is enabled." }

        return S3Client.builder()
            .endpointOverride(URI.create(properties.endpoint))
            .credentialsProvider(
                StaticCredentialsProvider.create(
                    AwsBasicCredentials.create(properties.accessKeyId, properties.secretAccessKey)
                )
            )
            .region(Region.of("auto"))
            .serviceConfiguration(
                S3Configuration.builder()
                    .pathStyleAccessEnabled(true)
                    .chunkedEncodingEnabled(false)
                    .build()
            )
            .build()
    }
}
