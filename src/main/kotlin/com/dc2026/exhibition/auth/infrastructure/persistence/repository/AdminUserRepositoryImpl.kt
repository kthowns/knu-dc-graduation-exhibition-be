package com.dc2026.exhibition.auth.infrastructure.persistence.repository

import com.dc2026.exhibition.auth.application.repository.AdminUserRepository
import com.dc2026.exhibition.auth.domain.entity.User
import org.springframework.stereotype.Repository

@Repository
class AdminUserRepositoryImpl(
    private val userJpaRepository: UserJpaRepository
) : AdminUserRepository {
    override fun findByUsername(username: String): User? {
        return userJpaRepository.findByUsernameAndDeletedAtIsNull(username)
    }
}