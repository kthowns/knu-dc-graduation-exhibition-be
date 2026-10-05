package com.dc2026.exhibition.common.config

import com.dc2026.exhibition.common.model.AuthUser
import org.springframework.context.annotation.Configuration
import org.springframework.data.domain.AuditorAware
import org.springframework.security.core.context.SecurityContextHolder
import java.util.Optional
import java.util.UUID

@Configuration
class JpaAuditorAware : AuditorAware<UUID> {
    override fun getCurrentAuditor(): Optional<UUID> {
        val authUser = SecurityContextHolder.getContext().authentication
            ?.takeIf { it.isAuthenticated }
            ?.principal as? AuthUser

        return Optional.ofNullable(authUser?.id)
    }
}
