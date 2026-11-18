package com.dc2026.exhibition.backoffice.application.port

import java.util.UUID

data class ImageFile(
    val bytes: ByteArray,
    val extension: String,
    val contentType: String,
    val fileKey: String = "${UUID.randomUUID()}.$extension"
)
