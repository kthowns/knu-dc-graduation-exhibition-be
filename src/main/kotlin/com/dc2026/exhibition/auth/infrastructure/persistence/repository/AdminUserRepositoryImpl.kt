package com.dc2026.exhibition.auth.infrastructure.persistence.repository

import com.dc2026.exhibition.auth.application.repository.AdminUserRepository
import com.dc2026.exhibition.auth.application.repository.AdminUserCredentials
import com.dc2026.exhibition.auth.application.repository.UserSessionState
import com.dc2026.exhibition.auth.domain.entity.QUser.user
import com.querydsl.core.types.Projections
import com.querydsl.jpa.impl.JPAQueryFactory
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
class AdminUserRepositoryImpl(private val query: JPAQueryFactory) : AdminUserRepository {
    override fun findByUsername(username: String): AdminUserCredentials? = query
        .select(Projections.constructor(AdminUserCredentials::class.java, user.id, user.password, user.role, user.expiredAt))
        .from(user).where(user.username.eq(username), user.deletedAt.isNull).fetchOne()

    override fun findSessionState(id: UUID): UserSessionState? = query
        .select(Projections.constructor(UserSessionState::class.java, user.role, user.expiredAt))
        .from(user).where(user.id.eq(id), user.deletedAt.isNull).fetchOne()
}
