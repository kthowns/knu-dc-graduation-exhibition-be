package com.dc2026.exhibition.commonimage.application.dto

import com.dc2026.exhibition.commonimage.domain.model.CommonImageType
import java.time.Instant
import java.util.UUID

data class CommonImageResult(
    val id: UUID, val name: String, val url: String,
    val type: CommonImageType, val priority: Int, val createdAt: Instant
)
