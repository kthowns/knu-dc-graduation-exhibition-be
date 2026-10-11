package com.dc2026.exhibition.backoffice.infrastructure.security

import com.dc2026.exhibition.auth.application.repository.AdminUserRepository
import com.dc2026.exhibition.common.model.AuthUser
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.web.filter.OncePerRequestFilter
import java.time.Instant

class AccountExpirationFilter(private val users: AdminUserRepository) : OncePerRequestFilter() {
    override fun doFilterInternal(request: HttpServletRequest, response: HttpServletResponse, chain: FilterChain) {
        val authentication = SecurityContextHolder.getContext().authentication
        val principal = authentication?.principal as? AuthUser
        if (principal != null && authentication.isAuthenticated) {
            val state = users.findSessionState(principal.id)
            if (state == null || state.role != principal.role || state.designerId != principal.designerId ||
                !state.expiredAt.isAfter(Instant.now())) {
                request.getSession(false)?.invalidate()
                SecurityContextHolder.clearContext()
                response.sendRedirect(request.contextPath + "/admin/login?expired")
                return
            }
        }
        chain.doFilter(request, response)
    }
}
