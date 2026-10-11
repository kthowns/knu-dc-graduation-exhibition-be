package com.dc2026.exhibition.backoffice.application.storage

/** Storage implementations return a permanent public URL, never an upload or signed URL. */
interface ImageStorage {
    fun store(image: ImageFile): StoredImage
    fun delete(image: StoredImage)
}

data class ImageFile(val bytes: ByteArray, val extension: String, val contentType: String)
data class StoredImage(val url: String)
