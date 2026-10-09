package com.dc2026.exhibition.auth.infrastructure.persistence.repository

import com.dc2026.exhibition.auth.application.repository.AdminUserRepository
import com.dc2026.exhibition.auth.application.repository.AdminUserCredentials
import com.dc2026.exhibition.auth.domain.entity.QUser.user
import com.querydsl.core.types.Projections
import com.querydsl.jpa.impl.JPAQueryFactory
import org.springframework.stereotype.Repository

@Repository
class AdminUserRepositoryImpl(private val query: JPAQueryFactory) : AdminUserRepository {
    override fun findByUsername(username: String): AdminUserCredentials? = query
        .select(Projections.constructor(AdminUserCredentials::class.java, user.id, user.password, user.role))
        .from(user).where(user.username.eq(username), user.deletedAt.isNull).fetchOne()
}
