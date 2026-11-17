package com.dc2026.exhibition.backoffice.application.repository

import java.time.Instant
import java.util.UUID
import com.dc2026.exhibition.auth.domain.entity.User
import com.dc2026.exhibition.designer.application.dto.DesignerOptionResult
import com.dc2026.exhibition.backoffice.application.dto.DesignerAccountResult

interface DesignerAccountRepository {
    fun findAccounts(): List<DesignerAccountResult>
    fun findAvailableDesigners(): List<DesignerOptionResult>
    fun updateExpiration(id: UUID?, expiration: Instant, actorId: UUID): Long
    fun findAccount(id: UUID): User?
    fun findByDesignerId(id: UUID): User?
    fun existsUsername(username: String): Boolean
    fun saveAndFlush(account: User): User
}
