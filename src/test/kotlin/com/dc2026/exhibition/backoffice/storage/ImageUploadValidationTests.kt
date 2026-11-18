package com.dc2026.exhibition.backoffice.storage

import com.dc2026.exhibition.backoffice.application.port.R2StorageClient
import com.dc2026.exhibition.backoffice.application.service.ImageUploadAuditService
import com.dc2026.exhibition.backoffice.application.service.ImageUploadService
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.verifyNoInteractions
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ImageUploadValidationTests {
    private val storage = mock(R2StorageClient::class.java)
    private val service = ImageUploadService(mock(ImageUploadAuditService::class.java), storage)

    @Test
    fun `image of exactly eight MiB is accepted`() {
        val output = ByteArrayOutputStream()
        ImageIO.write(BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", output)
        assertTrue(service.upload(output.toByteArray().copyOf(8 * 1024 * 1024)).endsWith(".png"))
    }

    @Test
    fun `invalid image data is rejected before storage`() {
        assertFailsWith<IllegalArgumentException> { service.upload(byteArrayOf()) }
        assertFailsWith<IllegalArgumentException> { service.upload(ByteArray(8 * 1024 * 1024 + 1)) }
        assertFailsWith<IllegalArgumentException> { service.upload("<svg/>".toByteArray()) }
        verifyNoInteractions(storage)
    }
}
