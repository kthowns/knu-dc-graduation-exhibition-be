package com.dc2026.exhibition.auth.application.repository

import com.dc2026.exhibition.auth.domain.model.UserRole
import java.util.UUID

interface AdminUserRepository {
    fun findByUsername(username: String): AdminUserCredentials?
}

data class AdminUserCredentials(val id: UUID, val password: String, val role: UserRole)
