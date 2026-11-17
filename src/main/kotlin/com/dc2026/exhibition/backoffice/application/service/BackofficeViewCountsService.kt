package com.dc2026.exhibition.backoffice.application.service

import com.dc2026.exhibition.auth.application.service.BackofficeAccess
import com.dc2026.exhibition.backoffice.application.repository.BackofficeViewCountsRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
@Transactional(readOnly = true)
class BackofficeViewCountsService(
    private val repository: BackofficeViewCountsRepository,
    private val access: BackofficeAccess
) {
    fun findDesignerViews(ids: Collection<UUID>): Map<UUID, Long> {
        access.requireAdmin()
        return repository.findDesignerViews(ids)
    }

    fun findProjectViews(ids: Collection<UUID>): Map<UUID, Long> {
        access.requireAdmin()
        return repository.findProjectViews(ids)
    }
}
