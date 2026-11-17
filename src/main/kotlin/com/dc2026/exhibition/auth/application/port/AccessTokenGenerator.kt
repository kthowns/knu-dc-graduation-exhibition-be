package com.dc2026.exhibition.auth.application.port

import com.dc2026.exhibition.auth.domain.model.UserRole
import java.util.UUID

interface AccessTokenGenerator {
    fun generateAccessToken(userId: UUID, role: UserRole): String
}
