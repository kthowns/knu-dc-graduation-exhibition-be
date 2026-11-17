package com.dc2026.exhibition.backoffice.application.dto

import java.time.Instant
import java.util.UUID

data class SupportReportResult(
    val id: UUID,
    val authorName: String,
    val content: String,
    val checked: Boolean,
    val createdAt: Instant
)
