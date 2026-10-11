package com.dc2026.exhibition.backoffice.infrastructure.account

import com.dc2026.exhibition.auth.domain.entity.QUser.user
import com.dc2026.exhibition.auth.domain.model.UserRole
import com.dc2026.exhibition.backoffice.application.account.DesignerAccountRepository
import com.dc2026.exhibition.backoffice.application.account.DesignerAccountResponse
import com.dc2026.exhibition.designer.domain.entity.QDesigner.designer
import com.querydsl.core.types.Projections
import com.querydsl.jpa.impl.JPAQueryFactory
import org.springframework.stereotype.Repository
import java.time.Instant
import java.util.UUID

@Repository
class DesignerAccountRepositoryImpl(private val query: JPAQueryFactory) : DesignerAccountRepository {
    override fun findAccounts(): List<DesignerAccountResponse> = query.select(Projections.constructor(
        DesignerAccountResponse::class.java, user.id, user.username, user.designerId, designer.name, user.expiredAt
    )).from(user).leftJoin(designer).on(user.designerId.eq(designer.id))
        .where(user.role.eq(UserRole.DESIGNER), user.deletedAt.isNull)
        .orderBy(user.username.asc(), user.id.asc()).fetch()

    override fun updateExpiration(id: UUID?, expiration: Instant, actorId: UUID): Long = query.update(user)
        .set(user.expiredAt, expiration).set(user.updatedAt, Instant.now()).set(user.updatedBy, actorId)
        .where(user.role.eq(UserRole.DESIGNER), user.deletedAt.isNull, id?.let(user.id::eq)).execute()
}
