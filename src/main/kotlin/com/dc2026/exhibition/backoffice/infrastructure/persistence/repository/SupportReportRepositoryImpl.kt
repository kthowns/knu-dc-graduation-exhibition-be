package com.dc2026.exhibition.backoffice.infrastructure.persistence.repository

import com.dc2026.exhibition.auth.domain.entity.QUser.user
import com.dc2026.exhibition.backoffice.application.repository.SupportReportRepository
import com.dc2026.exhibition.backoffice.application.dto.SupportReportResult
import com.dc2026.exhibition.backoffice.domain.entity.QSupportReport.supportReport
import com.dc2026.exhibition.backoffice.domain.entity.SupportReport
import com.querydsl.core.types.Projections
import com.querydsl.jpa.impl.JPAQueryFactory
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.Pageable
import org.springframework.data.repository.Repository
import java.util.UUID

interface SupportReportJpaRepository : Repository<SupportReport, UUID> {
    fun saveAndFlush(report: SupportReport): SupportReport
    fun findByIdAndDeletedAtIsNull(id: UUID): SupportReport?
}

@org.springframework.stereotype.Repository
class SupportReportRepositoryImpl(private val reports: SupportReportJpaRepository, private val query: JPAQueryFactory) : SupportReportRepository {
    override fun save(report: SupportReport) { reports.saveAndFlush(report) }
    override fun find(id: UUID): SupportReport? = reports.findByIdAndDeletedAtIsNull(id)

    override fun findPage(pageable: Pageable, checked: Boolean?): PageImpl<SupportReportResult> {
        val predicate = supportReport.deletedAt.isNull.and(checked?.let(supportReport.checked::eq))
        val content = query.select(Projections.constructor(SupportReportResult::class.java,
            supportReport.id, user.username.coalesce("알 수 없는 계정"), supportReport.content,
            supportReport.checked, supportReport.createdAt))
            .from(supportReport).leftJoin(user).on(user.id.eq(supportReport.createdBy))
            .where(predicate).orderBy(supportReport.checked.asc(), supportReport.createdAt.desc(), supportReport.id.desc())
            .offset(pageable.offset).limit(pageable.pageSize.toLong()).fetch()
        val total = query.select(supportReport.count()).from(supportReport).where(predicate).fetchOne() ?: 0L
        return PageImpl(content, pageable, total)
    }

    override fun countUnchecked(): Long = query.select(supportReport.count()).from(supportReport)
        .where(supportReport.deletedAt.isNull, supportReport.checked.isFalse).fetchOne() ?: 0L
}
