package com.dc2026.exhibition.backoffice.application.port

interface R2StorageClient {
    fun store(image: ImageFile)
    fun delete(fileKey: String)
}
