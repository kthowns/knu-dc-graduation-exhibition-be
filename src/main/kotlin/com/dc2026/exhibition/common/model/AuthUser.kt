package com.dc2026.exhibition.common.model

import com.dc2026.exhibition.auth.domain.model.UserRole
import java.util.UUID

data class AuthUser(
    val id: UUID,
    val role: UserRole,
    val designerId: UUID? = null,
)
