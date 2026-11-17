package com.dc2026.exhibition.backoffice.application.dto

import java.time.Instant
import java.util.UUID

data class DesignerAccountResult(
    val id: UUID,
    val username: String,
    val designerId: UUID?,
    val designerName: String?,
    val expiredAt: Instant
)
