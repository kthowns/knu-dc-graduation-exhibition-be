package com.dc2026.exhibition.backoffice.presentation.dto

import com.dc2026.exhibition.common.model.isImageFileKey
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component

@Component
class ImageCdn(@Value("\${storage.r2.cdn-base-url}") baseUrl: String) {
    val baseUrl = baseUrl.trimEnd('/')

    fun resolve(value: String?): String? = when {
        value.isNullOrBlank() -> null
        isImageFileKey(value) -> "$baseUrl/$value"
        value.startsWith("https://") || value.startsWith("http://") -> value
        else -> null
    }
}
