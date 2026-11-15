package com.dc2026.exhibition.commonimage.presentation.dto

import com.dc2026.exhibition.commonimage.domain.model.CommonImageType
import java.time.Instant
import java.util.UUID

data class CommonImageResponse(
    val id: UUID, val name: String, val url: String,
    val type: CommonImageType, val priority: Int, val createdAt: Instant
)
