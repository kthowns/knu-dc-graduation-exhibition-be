package com.dc2026.exhibition.backoffice.application.account

import java.time.Instant
import java.util.UUID
import com.dc2026.exhibition.auth.domain.entity.User
import com.dc2026.exhibition.designer.presentation.dto.DesignerOptionResponse

interface DesignerAccountRepository {
    fun findAccounts(): List<DesignerAccountResponse>
    fun findAvailableDesigners(): List<DesignerOptionResponse>
    fun updateExpiration(id: UUID?, expiration: Instant, actorId: UUID): Long
    fun findAccount(id: UUID): User?
    fun findByDesignerId(id: UUID): User?
    fun existsUsername(username: String): Boolean
    fun saveAndFlush(account: User): User
}

data class DesignerAccountResponse(
    val id: UUID, val username: String, val designerId: UUID?, val designerName: String?, val expiredAt: Instant
)
