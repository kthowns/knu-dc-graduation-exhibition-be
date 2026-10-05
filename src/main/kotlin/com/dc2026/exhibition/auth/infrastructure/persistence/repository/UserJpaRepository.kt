package com.dc2026.exhibition.auth.infrastructure.persistence.repository

import com.dc2026.exhibition.auth.domain.entity.User
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
interface UserJpaRepository : JpaRepository<User, UUID> {
    fun findByUsernameAndDeletedAtIsNull(username: String): User?
}