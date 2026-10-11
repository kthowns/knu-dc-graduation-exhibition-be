package com.dc2026.exhibition.backoffice.application.account

import com.dc2026.exhibition.common.exception.BusinessException
import com.dc2026.exhibition.common.exception.CommonErrorCode
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID
import com.dc2026.exhibition.auth.application.service.DesignerAccountDeletion
import com.dc2026.exhibition.auth.domain.entity.User
import com.dc2026.exhibition.auth.domain.model.UserRole
import com.dc2026.exhibition.designer.application.repository.DesignerRepository
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.dao.DataIntegrityViolationException

@Service
@PreAuthorize("hasRole('ADMIN')")
@Transactional(readOnly = true)
class DesignerAccountService(private val repository: DesignerAccountRepository,
                             private val designers: DesignerRepository,
                             private val encoder: PasswordEncoder) : DesignerAccountDeletion {
    fun getAccounts() = repository.findAccounts()
    fun getAvailableDesigners(): List<com.dc2026.exhibition.designer.presentation.dto.DesignerOptionResponse> {
        val linked = repository.findAccounts().mapNotNull { it.designerId }.toSet()
        return designers.findOptions().filter { it.id !in linked }
    }

    @Transactional
    fun create(username: String, designerId: UUID, expiration: Instant): IssuedAccountPassword {
        val name = username.trim()
        if (name.isBlank() || name.length > 255) throw BusinessException(CommonErrorCode.BAD_REQUEST)
        designers.findActiveForUpdate(designerId) ?: throw BusinessException(CommonErrorCode.RESOURCE_NOT_FOUND)
        if (repository.existsUsername(name) || repository.findByDesignerId(designerId) != null) duplicate()
        val password = UUID.randomUUID().toString()
        try {
            repository.saveAndFlush(User(name, requireNotNull(encoder.encode(password)), UserRole.DESIGNER, expiration, designerId))
        } catch (e: DataIntegrityViolationException) {
            if (generateSequence<Throwable>(e) { it.cause }.any {
                    it.message?.contains("uk_users_username") == true || it.message?.contains("uk_users_designer_id") == true
                }) duplicate()
            throw e
        }
        return IssuedAccountPassword(name, password)
    }

    @Transactional
    fun resetPassword(id: UUID): IssuedAccountPassword {
        val account = repository.findAccount(id) ?: throw BusinessException(CommonErrorCode.RESOURCE_NOT_FOUND)
        val password = UUID.randomUUID().toString()
        account.password = requireNotNull(encoder.encode(password))
        repository.saveAndFlush(account)
        return IssuedAccountPassword(account.username, password)
    }

    @Transactional
    fun delete(id: UUID, actorId: UUID) {
        val account = repository.findAccount(id) ?: throw BusinessException(CommonErrorCode.RESOURCE_NOT_FOUND)
        account.delete(actorId)
    }

    @Transactional
    override fun deleteByDesigner(designerId: UUID, actorId: UUID) {
        repository.findByDesignerId(designerId)?.delete(actorId)
    }

    private fun duplicate(): Nothing = throw BusinessException(DesignerAccountErrorCode.DUPLICATE_ACCOUNT)

    @Transactional
    fun updateExpiration(id: UUID?, expiration: Instant, actorId: UUID): Long {
        val count = repository.updateExpiration(id, expiration, actorId)
        if (id != null && count == 0L) throw BusinessException(CommonErrorCode.RESOURCE_NOT_FOUND)
        return count
    }
}

class IssuedAccountPassword(val username: String, val password: String)
