package com.dc2026.exhibition.auth.infrastructure.persistence.repository

import com.dc2026.exhibition.auth.application.repository.AdminUserRepository
import com.dc2026.exhibition.auth.application.repository.AdminUserCredentials
import com.dc2026.exhibition.auth.application.repository.UserSessionState
import com.dc2026.exhibition.auth.domain.entity.QUser.user
import com.querydsl.core.types.Projections
import com.querydsl.jpa.impl.JPAQueryFactory
import org.springframework.stereotype.Repository
import java.util.UUID
import com.dc2026.exhibition.designer.domain.entity.QDesigner.designer
import com.dc2026.exhibition.auth.domain.model.UserRole

@Repository
class AdminUserRepositoryImpl(private val query: JPAQueryFactory) : AdminUserRepository {
    private val usable = user.deletedAt.isNull.and(user.role.eq(UserRole.ADMIN)
        .or(designer.id.isNotNull.and(designer.deletedAt.isNull)))
    override fun findByUsername(username: String): AdminUserCredentials? = query
        .select(Projections.constructor(AdminUserCredentials::class.java, user.id, user.password, user.role, user.expiredAt, user.designerId))
        .from(user).leftJoin(designer).on(user.designerId.eq(designer.id)).where(user.username.eq(username), usable).fetchOne()

    override fun findSessionState(id: UUID): UserSessionState? = query
        .select(Projections.constructor(UserSessionState::class.java, user.role, user.expiredAt, user.designerId))
        .from(user).leftJoin(designer).on(user.designerId.eq(designer.id)).where(user.id.eq(id), usable).fetchOne()
}
