package com.dc2026.exhibition.common.model

import com.dc2026.exhibition.auth.domain.model.UserRole
import java.util.UUID
import java.io.Serializable

data class AuthUser(
    val id: UUID,
    val role: UserRole,
    val designerId: UUID? = null,
) : Serializable {
    companion object {
        private const val serialVersionUID: Long = 1L
    }
}
