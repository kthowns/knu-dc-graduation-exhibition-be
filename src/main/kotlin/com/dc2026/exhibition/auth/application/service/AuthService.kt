package com.dc2026.exhibition.auth.application.service

import com.dc2026.exhibition.auth.application.repository.AdminUserRepository
import com.dc2026.exhibition.auth.domain.entity.User
import com.dc2026.exhibition.auth.infrastructure.jwt.JwtProvider
import com.dc2026.exhibition.common.exception.AuthErrorCode
import com.dc2026.exhibition.common.exception.BusinessException
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service

@Service
class AuthService(
    private val adminUserRepository: AdminUserRepository,
    private val passwordEncoder: PasswordEncoder,
    private val jwtProvider: JwtProvider
) {
    fun login(username: String, password: String): String {
        // TODO: AuthenticationManager를 통한 Spring Security Framework 활용

        val user: User = adminUserRepository.findByUsername(username)
            ?: throw BusinessException(AuthErrorCode.AUTHORIZATION_FAILED)

        if (!passwordEncoder.matches(password, user.password)) {
            throw BusinessException(AuthErrorCode.AUTHORIZATION_FAILED)
        }

        return jwtProvider.generateAccessToken(user.id!!, user.role)
    }
}