package com.dc2026.exhibition.backoffice.infrastructure.persistence.repository

import com.dc2026.exhibition.backoffice.application.repository.DashboardStatisticsCounts
import com.dc2026.exhibition.backoffice.application.repository.DashboardStatisticsRepository
import com.dc2026.exhibition.auth.domain.entity.QUser.user
import com.dc2026.exhibition.auth.domain.model.UserRole
import com.dc2026.exhibition.committee.domain.entity.QCommittee.committee
import com.dc2026.exhibition.committee.domain.entity.QCommitteeTeam.committeeTeam
import com.dc2026.exhibition.designer.domain.entity.QDesigner.designer
import com.dc2026.exhibition.guestbook.domain.entity.QGuestbook.guestbook
import com.dc2026.exhibition.professor.domain.entity.QProfessor.professor
import com.dc2026.exhibition.project.domain.entity.QProject.project
import com.dc2026.exhibition.commonimage.domain.entity.QCommonImage.commonImage
import com.querydsl.jpa.impl.JPAQueryFactory
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
class DashboardStatisticsRepositoryImpl(private val query: JPAQueryFactory) : DashboardStatisticsRepository {
    override fun findCounts(designerId: UUID?): DashboardStatisticsCounts {
        val designerCount = query.select(designer.count()).from(designer)
            .where(designer.deletedAt.isNull, designerId?.let(designer.id::eq)).fetchOne() ?: 0L
        val projectCount = query.select(project.count()).from(project)
            .where(project.deletedAt.isNull, project.designer.deletedAt.isNull,
                designerId?.let(project.designer.id::eq)).fetchOne() ?: 0L
        if (designerId != null) return DashboardStatisticsCounts(designers = designerCount, projects = projectCount)

        return DashboardStatisticsCounts(
            designers = designerCount,
            projects = projectCount,
            commonImages = query.select(commonImage.count()).from(commonImage)
                .where(commonImage.deletedAt.isNull).fetchOne() ?: 0L,
            professors = query.select(professor.count()).from(professor)
                .where(professor.deletedAt.isNull).fetchOne() ?: 0L,
            guestbooks = query.select(guestbook.count()).from(guestbook)
                .where(guestbook.deletedAt.isNull).fetchOne() ?: 0L,
            committeeTeams = query.select(committeeTeam.count()).from(committeeTeam)
                .where(committeeTeam.deletedAt.isNull).fetchOne() ?: 0L,
            committeeMembers = query.select(committee.count()).from(committee)
                .where(committee.deletedAt.isNull, committee.committeeTeam.deletedAt.isNull).fetchOne() ?: 0L,
            designerAccounts = query.select(user.count()).from(user)
                .where(user.deletedAt.isNull, user.role.eq(UserRole.DESIGNER)).fetchOne() ?: 0L
        )
    }
}
