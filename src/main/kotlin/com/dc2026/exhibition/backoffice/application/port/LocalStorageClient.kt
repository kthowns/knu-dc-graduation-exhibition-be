package com.dc2026.exhibition.backoffice.application.port

interface LocalStorageClient {
    fun store(image: ImageFile): String
    fun delete(url: String)
}
