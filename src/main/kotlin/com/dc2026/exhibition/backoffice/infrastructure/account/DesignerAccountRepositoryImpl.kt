package com.dc2026.exhibition.backoffice.infrastructure.account

import com.dc2026.exhibition.auth.domain.entity.QUser.user
import com.dc2026.exhibition.common.querydsl.collateC
import com.dc2026.exhibition.auth.domain.model.UserRole
import com.dc2026.exhibition.backoffice.application.account.DesignerAccountRepository
import com.dc2026.exhibition.backoffice.application.account.DesignerAccountResponse
import com.dc2026.exhibition.designer.domain.entity.QDesigner.designer
import com.querydsl.core.types.Projections
import com.querydsl.jpa.impl.JPAQueryFactory
import com.querydsl.jpa.JPAExpressions
import com.dc2026.exhibition.designer.presentation.dto.DesignerOptionResponse
import org.springframework.stereotype.Repository
import java.time.Instant
import java.util.UUID
import com.dc2026.exhibition.auth.domain.entity.User
import com.dc2026.exhibition.auth.infrastructure.persistence.repository.UserJpaRepository
import jakarta.persistence.LockModeType

@Repository
class DesignerAccountRepositoryImpl(private val query: JPAQueryFactory, private val users: UserJpaRepository) : DesignerAccountRepository {
    override fun findAccounts(): List<DesignerAccountResponse> = query.select(Projections.constructor(
        DesignerAccountResponse::class.java, user.id, user.username, user.designerId, designer.name, user.expiredAt
    )).from(user).leftJoin(designer).on(user.designerId.eq(designer.id))
        .where(user.role.eq(UserRole.DESIGNER), user.deletedAt.isNull)
        .orderBy(user.username.collateC().asc(), user.id.asc()).fetch()

    override fun findAvailableDesigners(): List<DesignerOptionResponse> = query.select(Projections.constructor(
        DesignerOptionResponse::class.java, designer.id, designer.name, designer.majorType
    )).from(designer)
        .where(designer.deletedAt.isNull, JPAExpressions.selectOne().from(user)
            .where(user.designerId.eq(designer.id), user.role.eq(UserRole.DESIGNER), user.deletedAt.isNull)
            .notExists())
        .orderBy(designer.name.collateC().asc(), designer.id.asc()).fetch()

    override fun updateExpiration(id: UUID?, expiration: Instant, actorId: UUID): Long = query.update(user)
        .set(user.expiredAt, expiration).set(user.updatedAt, Instant.now()).set(user.updatedBy, actorId)
        .where(user.role.eq(UserRole.DESIGNER), user.deletedAt.isNull, id?.let(user.id::eq)).execute()

    override fun findAccount(id: UUID): User? = query.selectFrom(user)
        .where(user.id.eq(id), user.role.eq(UserRole.DESIGNER), user.deletedAt.isNull)
        .setLockMode(LockModeType.PESSIMISTIC_WRITE).fetchOne()
    override fun findByDesignerId(id: UUID): User? = query.selectFrom(user)
        .where(user.designerId.eq(id), user.role.eq(UserRole.DESIGNER), user.deletedAt.isNull).fetchOne()
    override fun existsUsername(username: String): Boolean = query.selectOne().from(user)
        .where(user.username.eq(username), user.deletedAt.isNull).fetchFirst() != null
    override fun saveAndFlush(account: User) = users.saveAndFlush(account)
}
