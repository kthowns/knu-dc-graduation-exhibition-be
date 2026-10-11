package com.dc2026.exhibition.backoffice.application.account

import com.dc2026.exhibition.common.exception.BusinessException
import com.dc2026.exhibition.common.exception.CommonErrorCode
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

@Service
@PreAuthorize("hasRole('ADMIN')")
@Transactional(readOnly = true)
class DesignerAccountService(private val repository: DesignerAccountRepository) {
    fun getAccounts() = repository.findAccounts()

    @Transactional
    fun updateExpiration(id: UUID?, expiration: Instant, actorId: UUID): Long {
        val count = repository.updateExpiration(id, expiration, actorId)
        if (id != null && count == 0L) throw BusinessException(CommonErrorCode.RESOURCE_NOT_FOUND)
        return count
    }
}
