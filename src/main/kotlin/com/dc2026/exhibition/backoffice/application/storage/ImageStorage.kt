package com.dc2026.exhibition.backoffice.application.storage

/** 저장소 구현은 업로드용 URL이나 서명 URL 대신 영구 공개 URL을 반환 */
interface ImageStorage {
    fun store(image: ImageFile): StoredImage
    fun delete(image: StoredImage)
}

data class ImageFile(val bytes: ByteArray, val extension: String, val contentType: String)
data class StoredImage(val url: String)
