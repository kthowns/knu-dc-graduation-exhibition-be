package com.dc2026.exhibition.auth.application.repository

import com.dc2026.exhibition.auth.domain.model.UserRole
import java.util.UUID
import java.time.Instant

interface AdminUserRepository {
    fun findByUsername(username: String): AdminUserCredentials?
    fun findSessionState(id: UUID): UserSessionState?
}

data class AdminUserCredentials(val id: UUID, val password: String, val role: UserRole, val expiredAt: Instant, val designerId: UUID?)
data class UserSessionState(val role: UserRole, val expiredAt: Instant, val designerId: UUID?)
