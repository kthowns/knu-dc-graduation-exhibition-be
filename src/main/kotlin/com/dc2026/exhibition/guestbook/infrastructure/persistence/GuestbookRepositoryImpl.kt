package com.dc2026.exhibition.guestbook.infrastructure.persistence

import com.dc2026.exhibition.guestbook.application.repository.GuestbookRepository
import com.dc2026.exhibition.guestbook.domain.entity.Guestbook
import com.dc2026.exhibition.guestbook.domain.entity.QGuestbook.guestbook
import com.dc2026.exhibition.guestbook.presentation.dto.GuestbookResponse
import com.dc2026.exhibition.guestbook.presentation.dto.AdminGuestbookResponse
import com.querydsl.core.types.Projections
import com.querydsl.jpa.impl.JPAQueryFactory
import jakarta.persistence.LockModeType
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.Pageable
import org.springframework.data.repository.Repository
import org.springframework.stereotype.Component
import java.util.UUID

interface GuestbookJpaRepository : Repository<Guestbook, UUID> {
    fun saveAndFlush(guestbook: Guestbook): Guestbook
}

@Component
class GuestbookRepositoryImpl(private val query: JPAQueryFactory, private val repository: GuestbookJpaRepository) : GuestbookRepository {
    override fun findActive(pageable: Pageable): PageImpl<GuestbookResponse> {
        val content = query.select(Projections.constructor(GuestbookResponse::class.java,
            guestbook.id, guestbook.authorName, guestbook.content, guestbook.createdAt))
            .from(guestbook).where(guestbook.deletedAt.isNull).orderBy(*order(pageable))
            .offset(pageable.offset).limit(pageable.pageSize.toLong()).fetch()
        val count = query.select(guestbook.count()).from(guestbook).where(guestbook.deletedAt.isNull).fetchOne() ?: 0L
        return PageImpl(content, pageable, count)
    }

    override fun findAll(pageable: Pageable): PageImpl<AdminGuestbookResponse> {
        val content = query.select(Projections.constructor(AdminGuestbookResponse::class.java,
            guestbook.id, guestbook.authorName, guestbook.content, guestbook.createdAt, guestbook.deletedAt))
            .from(guestbook).orderBy(*order(pageable)).offset(pageable.offset).limit(pageable.pageSize.toLong()).fetch()
        val count = query.select(guestbook.count()).from(guestbook).fetchOne() ?: 0L
        return PageImpl(content, pageable, count)
    }

    private fun order(pageable: Pageable) = if (pageable.sort.getOrderFor("createdAt")?.isAscending == true)
        arrayOf(guestbook.createdAt.asc(), guestbook.id.asc())
    else arrayOf(guestbook.createdAt.desc(), guestbook.id.desc())

    override fun findForUpdate(id: UUID): Guestbook? = query.selectFrom(guestbook)
        .where(guestbook.id.eq(id)).setLockMode(LockModeType.PESSIMISTIC_WRITE).fetchOne()
    override fun save(guestbook: Guestbook) = repository.saveAndFlush(guestbook)
}