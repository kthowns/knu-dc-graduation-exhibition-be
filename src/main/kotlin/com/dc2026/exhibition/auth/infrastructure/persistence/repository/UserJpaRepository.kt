package com.dc2026.exhibition.auth.infrastructure.persistence.repository

import com.dc2026.exhibition.auth.domain.entity.User
import org.springframework.data.repository.Repository
import java.util.UUID

interface UserJpaRepository : Repository<User, UUID> {
    fun saveAndFlush(entity: User): User
}
