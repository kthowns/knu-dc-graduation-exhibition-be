package com.dc2026.exhibition.auth.application.service

import com.dc2026.exhibition.auth.application.repository.AdminUserRepository
import com.dc2026.exhibition.auth.application.port.AccessTokenGenerator
import com.dc2026.exhibition.common.exception.AuthErrorCode
import com.dc2026.exhibition.common.exception.BusinessException
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import com.dc2026.exhibition.auth.domain.model.UserRole
import java.time.Instant

@Service
class AuthService(
    private val adminUserRepository: AdminUserRepository,
    private val passwordEncoder: PasswordEncoder,
    private val accessTokenGenerator: AccessTokenGenerator
) {
    fun login(username: String, password: String): String {
        // TODO: AuthenticationManager를 통한 Spring Security Framework 활용

        val user = adminUserRepository.findByUsername(username)
            ?: throw BusinessException(AuthErrorCode.AUTHORIZATION_FAILED)

        if (!passwordEncoder.matches(password, user.password) || user.role != UserRole.ADMIN ||
            !user.expiredAt.isAfter(Instant.now())) {
            throw BusinessException(AuthErrorCode.AUTHORIZATION_FAILED)
        }

        return accessTokenGenerator.generateAccessToken(user.id, user.role)
    }
}
