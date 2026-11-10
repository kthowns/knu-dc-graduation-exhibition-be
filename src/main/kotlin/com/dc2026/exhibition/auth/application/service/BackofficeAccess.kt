package com.dc2026.exhibition.auth.application.service

import com.dc2026.exhibition.auth.application.repository.AdminUserRepository
import com.dc2026.exhibition.common.exception.BusinessException
import com.dc2026.exhibition.common.exception.CommonErrorCode
import com.dc2026.exhibition.common.model.AuthUser
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.stereotype.Component
import java.time.Instant
import java.util.UUID

@Component
class BackofficeAccess(private val users: AdminUserRepository) {
    fun isDesigner() = SecurityContextHolder.getContext().authentication?.authorities
        ?.any { it.authority == "ROLE_DESIGNER" } == true

    fun isAdmin() = SecurityContextHolder.getContext().authentication?.authorities
        ?.any { it.authority == "ROLE_ADMIN" } == true

    fun requireAdmin() {
        if (!isAdmin()) denied()
    }

    private fun ownDesignerId(): UUID {
        if (!isDesigner()) denied()
        val principal = SecurityContextHolder.getContext().authentication?.principal as? AuthUser ?: denied()
        val state = users.findSessionState(principal.id) ?: denied()
        if (!state.expiredAt.isAfter(Instant.now()) || state.role != principal.role || state.designerId != principal.designerId) denied()
        return state.designerId ?: denied()
    }

    fun requireDesigner(id: UUID) {
        if (isDesigner()) { if (ownDesignerId() != id) denied() } else requireAdmin()
    }

    fun queryDesignerId(): UUID? {
        if (!isDesigner()) { requireAdmin(); return null }
        val principal = SecurityContextHolder.getContext().authentication?.principal as? AuthUser ?: denied()
        return principal.designerId ?: denied()
    }

    fun scopedDesignerId(requested: UUID?): UUID? {
        val own = queryDesignerId() ?: return requested
        if (requested != null && requested != own) denied()
        return own
    }
    fun denied(): Nothing = throw BusinessException(CommonErrorCode.FORBIDDEN)
}
