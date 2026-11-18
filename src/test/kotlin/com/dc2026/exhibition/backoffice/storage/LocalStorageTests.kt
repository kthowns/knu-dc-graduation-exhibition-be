package com.dc2026.exhibition.backoffice.storage

import com.dc2026.exhibition.backoffice.application.port.ImageFile
import com.dc2026.exhibition.backoffice.application.port.LocalStorageClient
import com.dc2026.exhibition.backoffice.application.service.ImageUploadAuditService
import com.dc2026.exhibition.backoffice.application.service.ImageUploadFailedException
import com.dc2026.exhibition.backoffice.application.service.ImageUploadService
import com.dc2026.exhibition.backoffice.infrastructure.config.LocalStorageProperties
import com.dc2026.exhibition.backoffice.infrastructure.storage.LocalStorage
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.mockito.Mockito.mock
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.nio.file.Path
import javax.imageio.ImageIO
import kotlin.test.assertContentEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class LocalStorageTests {
    @TempDir
    lateinit var directory: Path

    @Test
    fun `validated image is stored with a unique name and public URL`() {
        val output = ByteArrayOutputStream()
        ImageIO.write(BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", output)
        val bytes = output.toByteArray()
        val service = service()
        val first = service.upload(bytes)
        val second = service.upload(bytes)
        assertTrue(first.startsWith("https://images.example.com/"))
        assertTrue(first.endsWith(".png"))
        assertTrue(first != second)
        assertContentEquals(bytes, Files.readAllBytes(directory.resolve(first.substringAfterLast('/'))))
    }

    @Test
    fun `image of exactly eight MiB is accepted`() {
        val output = java.io.ByteArrayOutputStream()
        javax.imageio.ImageIO.write(
            java.awt.image.BufferedImage(2, 2, java.awt.image.BufferedImage.TYPE_INT_RGB),
            "png",
            output
        )
        val bytes = output.toByteArray().copyOf(8 * 1024 * 1024)
        val stored = service().upload(bytes)
        assertContentEquals(bytes, Files.readAllBytes(directory.resolve(stored.substringAfterLast('/'))))
    }

    @Test
    fun `empty oversized and non image files are rejected without storing files`() {
        val service = service()
        assertFailsWith<IllegalArgumentException> { service.upload(byteArrayOf()) }
        assertFailsWith<IllegalArgumentException> { service.upload(ByteArray(8 * 1024 * 1024 + 1)) }
        assertFailsWith<IllegalArgumentException> { service.upload("<svg onload='alert(1)'></svg>".toByteArray()) }
        Files.list(directory).use { assertTrue(it.findAny().isEmpty) }
    }

    @Test
    fun `audit failure attempts deletion and preserves failure when deletion also fails`() {
        val stored = "/api/images/test.png"
        val original = IllegalStateException("audit failed")
        val cleanup = IllegalStateException("delete failed")
        var deleted = false
        val storage = object : LocalStorageClient {
            override fun store(image: ImageFile) = stored
            override fun delete(url: String) {
                deleted = true
                throw cleanup
            }
        }
        val audits = mock(
            ImageUploadAuditService::class.java,
            org.mockito.stubbing.Answer { throw original }
        )
        val bytes =
            ByteArrayOutputStream().also { ImageIO.write(BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", it) }
                .toByteArray()
        val failure = assertFailsWith<ImageUploadFailedException> { ImageUploadService(storage, audits).upload(bytes) }
        assertTrue(deleted)
        kotlin.test.assertSame(original, failure.cause)
        kotlin.test.assertContentEquals(arrayOf(cleanup), original.suppressed)
    }

    @Test
    fun `local deletion removes only a receipt from this storage and rejects path traversal`() {
        val storage = LocalStorage(LocalStorageProperties(directory.toString(), "https://images.example.com"))
        val stored = storage.store(ImageFile(byteArrayOf(1), "png", "image/png"))
        val file = directory.resolve(stored.substringAfterLast('/'))
        assertTrue(Files.exists(file))
        assertFailsWith<IllegalArgumentException> { storage.delete("https://images.example.com/../outside.png") }
        assertFailsWith<IllegalArgumentException> { storage.delete("https://elsewhere.example.com/${file.fileName}") }
        assertTrue(Files.exists(file))
        storage.delete(stored)
        assertTrue(Files.notExists(file))
    }

    private fun service() = ImageUploadService(
        LocalStorage(LocalStorageProperties(directory.toString(), "https://images.example.com")),
        mock(ImageUploadAuditService::class.java)
    )
}
