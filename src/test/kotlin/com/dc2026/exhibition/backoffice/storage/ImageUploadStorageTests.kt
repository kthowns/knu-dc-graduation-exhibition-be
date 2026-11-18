package com.dc2026.exhibition.backoffice.storage

import com.dc2026.exhibition.backoffice.application.port.ImageFile
import com.dc2026.exhibition.backoffice.application.port.LocalStorageClient
import com.dc2026.exhibition.backoffice.application.port.R2StorageClient
import com.dc2026.exhibition.backoffice.application.service.ImageUploadAuditService
import com.dc2026.exhibition.backoffice.application.service.ImageUploadFailedException
import com.dc2026.exhibition.backoffice.application.service.ImageUploadService
import com.dc2026.exhibition.backoffice.infrastructure.storage.R2Storage
import com.dc2026.exhibition.backoffice.infrastructure.config.R2StorageProperties
import org.junit.jupiter.api.Test
import org.mockito.ArgumentCaptor
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import software.amazon.awssdk.core.sync.RequestBody
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.model.PutObjectRequest
import software.amazon.awssdk.services.s3.model.PutObjectResponse
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ImageUploadStorageTests {
    @Test
    fun `service stores identical content under one key and returns the legacy local URL`() {
        val stores = memoryStores()
        val audit = mock(ImageUploadAuditService::class.java)
        val service = ImageUploadService(stores.local, audit, stores.r2)
        val bytes = png()

        val stored = service.upload(bytes)
        val key = stored.substringAfterLast('/')

        assertEquals("/api/images/$key", stored)
        assertEquals(key, stores.localObjects.keys.single())
        assertEquals(key, stores.r2Objects.keys.single())
        assertContentEquals(bytes, stores.localObjects.getValue(key))
        assertContentEquals(bytes, stores.r2Objects.getValue(key))
        verify(audit).record(stored, stores.uploadedImages.single())
    }

    @Test
    fun `R2 write failure cleans up both stores and fails the upload`() {
        val stores = memoryStores(failR2AfterWrite = true)
        val failure = assertFailsWith<ImageUploadFailedException> {
            ImageUploadService(stores.local, mock(ImageUploadAuditService::class.java), stores.r2).upload(png())
        }

        assertEquals(0, stores.localObjects.size)
        assertEquals(0, stores.r2Objects.size)
        assertEquals("simulated R2 write failure", failure.cause?.message)
    }

    @Test
    fun `local write failure prevents R2 write and fails the upload`() {
        val stores = memoryStores(failLocalStore = true)
        val failure = assertFailsWith<ImageUploadFailedException> {
            ImageUploadService(stores.local, mock(ImageUploadAuditService::class.java), stores.r2).upload(png())
        }

        assertEquals("simulated local write failure", failure.cause?.message)
        assertEquals(0, stores.r2StoreCalls.get())
        assertEquals(0, stores.r2Objects.size)
    }

    @Test
    fun `audit failure removes the image from both stores`() {
        val stores = memoryStores()
        val audit = mock(
            ImageUploadAuditService::class.java,
            org.mockito.stubbing.Answer { throw IllegalStateException("simulated audit failure") }
        )
        val failure = assertFailsWith<ImageUploadFailedException> {
            ImageUploadService(stores.local, audit, stores.r2).upload(png())
        }

        assertEquals("simulated audit failure", failure.cause?.message)
        assertEquals(0, stores.localObjects.size)
        assertEquals(0, stores.r2Objects.size)
    }

    @Test
    fun `cleanup failures remain attached to the original R2 failure`() {
        val stores = memoryStores(failR2AfterWrite = true, failLocalDelete = true, failR2Delete = true)
        val failure = assertFailsWith<ImageUploadFailedException> {
            ImageUploadService(stores.local, mock(ImageUploadAuditService::class.java), stores.r2).upload(png())
        }

        assertEquals(2, failure.cause?.suppressed?.size)
        assertEquals(1, stores.localObjects.size)
        assertEquals(1, stores.r2Objects.size)
    }

    @Test
    fun `R2 adapter uploads content under the provided object key`() {
        val client = mock(S3Client::class.java)
        val bytes = byteArrayOf(1, 2, 3)
        val image = ImageFile(bytes, "png", "image/png", "550e8400-e29b-41d4-a716-446655440000.png")
        val properties = R2StorageProperties(
            endpoint = "https://account.r2.cloudflarestorage.com",
            bucket = "images",
            accessKeyId = "test-access-key",
            secretAccessKey = "test-secret-key"
        )
        `when`(client.putObject(
            org.mockito.ArgumentMatchers.any(PutObjectRequest::class.java),
            org.mockito.ArgumentMatchers.any(RequestBody::class.java)
        )).thenReturn(PutObjectResponse.builder().build())

        R2Storage(client, properties).store(image)

        val request = ArgumentCaptor.forClass(PutObjectRequest::class.java)
        val body = ArgumentCaptor.forClass(RequestBody::class.java)
        verify(client).putObject(request.capture(), body.capture())
        assertEquals("images", request.value.bucket())
        assertEquals(image.fileKey, request.value.key())
        assertEquals(image.contentType, request.value.contentType())
        assertContentEquals(bytes, body.value.contentStreamProvider().newStream().use { it.readAllBytes() })
    }

    private fun memoryStores(
        failLocalStore: Boolean = false,
        failR2AfterWrite: Boolean = false,
        failLocalDelete: Boolean = false,
        failR2Delete: Boolean = false
    ): MemoryStores {
        val localObjects = mutableMapOf<String, ByteArray>()
        val r2Objects = mutableMapOf<String, ByteArray>()
        val uploadedImages = mutableListOf<ImageFile>()
        val r2StoreCalls = AtomicInteger()
        val local = object : LocalStorageClient {
            override fun store(image: ImageFile): String {
                if (failLocalStore) throw IllegalStateException("simulated local write failure")
                uploadedImages += image
                localObjects[image.fileKey] = image.bytes.copyOf()
                return "/api/images/${image.fileKey}"
            }

            override fun delete(url: String) {
                if (failLocalDelete) throw IllegalStateException("simulated local cleanup failure")
                localObjects.remove(url.substringAfterLast('/'))
            }
        }
        val r2 = object : R2StorageClient {
            override fun store(image: ImageFile) {
                r2StoreCalls.incrementAndGet()
                r2Objects[image.fileKey] = image.bytes.copyOf()
                if (failR2AfterWrite) throw IllegalStateException("simulated R2 write failure")
            }

            override fun delete(fileKey: String) {
                if (failR2Delete) throw IllegalStateException("simulated R2 cleanup failure")
                r2Objects.remove(fileKey)
            }
        }
        return MemoryStores(local, r2, localObjects, r2Objects, uploadedImages, r2StoreCalls)
    }

    private fun png(): ByteArray = ByteArrayOutputStream().also {
        javax.imageio.ImageIO.write(BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", it)
    }.toByteArray()

    private data class MemoryStores(
        val local: LocalStorageClient,
        val r2: R2StorageClient,
        val localObjects: MutableMap<String, ByteArray>,
        val r2Objects: MutableMap<String, ByteArray>,
        val uploadedImages: List<ImageFile>,
        val r2StoreCalls: AtomicInteger
    )
}
