package com.dc2026.exhibition.backoffice.application.account

import java.time.Instant
import java.util.UUID

interface DesignerAccountRepository {
    fun findAccounts(): List<DesignerAccountResponse>
    fun updateExpiration(id: UUID?, expiration: Instant, actorId: UUID): Long
}

data class DesignerAccountResponse(
    val id: UUID, val username: String, val designerId: UUID?, val designerName: String?, val expiredAt: Instant
)
