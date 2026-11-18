package com.dc2026.exhibition.backoffice.infrastructure.storage

import com.dc2026.exhibition.backoffice.application.port.ImageFile
import com.dc2026.exhibition.backoffice.application.port.R2StorageClient
import com.dc2026.exhibition.backoffice.infrastructure.config.R2StorageProperties
import org.springframework.stereotype.Component
import software.amazon.awssdk.core.sync.RequestBody
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest
import software.amazon.awssdk.services.s3.model.PutObjectRequest

@Component
class R2Storage(
    private val client: S3Client,
    private val properties: R2StorageProperties
) : R2StorageClient {
    override fun store(image: ImageFile) {
        client.putObject(
            PutObjectRequest.builder()
                .bucket(properties.bucket)
                .key(image.fileKey)
                .contentType(image.contentType)
                .build(),
            RequestBody.fromBytes(image.bytes)
        )
    }

    override fun delete(fileKey: String) {
        require(Regex("[0-9a-f-]{36}\\.(jpg|png|gif)").matches(fileKey)) { "잘못된 이미지 파일 키입니다." }
        client.deleteObject(
            DeleteObjectRequest.builder()
                .bucket(properties.bucket)
                .key(fileKey)
                .build()
        )
    }
}
