package com.dc2026.exhibition.backoffice.infrastructure.security

import com.dc2026.exhibition.auth.application.repository.AdminUserRepository
import com.dc2026.exhibition.auth.domain.model.UserRole
import com.dc2026.exhibition.common.model.AuthUser
import org.springframework.security.authentication.AuthenticationProvider
import org.springframework.security.authentication.BadCredentialsException
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.Authentication
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID
import java.time.Instant

@Component
class AdminAuthenticationProvider(
    private val users: AdminUserRepository,
    private val passwordEncoder: PasswordEncoder
) : AuthenticationProvider {
    private val missingUserPassword = requireNotNull(passwordEncoder.encode(UUID.randomUUID().toString()))

    @Transactional(readOnly = true)
    override fun authenticate(authentication: Authentication): Authentication {
        val user = users.findByUsername(authentication.name)
        val password = authentication.credentials?.toString().orEmpty()
        val matches = passwordEncoder.matches(password, user?.password ?: missingUserPassword)
        if (user == null || user.role != UserRole.ADMIN || !matches || !user.expiredAt.isAfter(Instant.now())) {
            throw BadCredentialsException("관리자 인증에 실패했습니다.")
        }
        return UsernamePasswordAuthenticationToken.authenticated(
            AuthUser(requireNotNull(user.id), user.role), null,
            listOf(SimpleGrantedAuthority("ROLE_ADMIN"))
        )
    }

    override fun supports(authentication: Class<*>) =
        UsernamePasswordAuthenticationToken::class.java.isAssignableFrom(authentication)
}
