package com.dc2026.exhibition.backoffice.infrastructure.dashboard

import com.dc2026.exhibition.auth.application.service.BackofficeAccess
import com.dc2026.exhibition.backoffice.application.report.SupportReportRepository
import com.dc2026.exhibition.auth.domain.entity.QUser.user
import com.dc2026.exhibition.auth.domain.model.UserRole
import com.dc2026.exhibition.committee.entity.QCommittee.committee
import com.dc2026.exhibition.committee.entity.QCommitteeTeam.committeeTeam
import com.dc2026.exhibition.designer.domain.entity.QDesigner.designer
import com.dc2026.exhibition.guestbook.domain.entity.QGuestbook.guestbook
import com.dc2026.exhibition.professor.domain.entity.QProfessor.professor
import com.dc2026.exhibition.project.domain.entity.QProject.project
import com.dc2026.exhibition.commonimage.domain.entity.QCommonImage.commonImage
import com.querydsl.jpa.impl.JPAQueryFactory
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

data class DashboardStatistic(val label: String, val count: Long)

@Component
class DashboardStatistics(private val query: JPAQueryFactory, private val access: BackofficeAccess,
                          private val reports: SupportReportRepository) {
    @Transactional(readOnly = true)
    fun find(): Map<String, List<DashboardStatistic>> {
        val designerId = access.queryDesignerId()
        val statistics = linkedMapOf(
            "designers" to listOf(DashboardStatistic("디자이너 수", query.select(designer.count()).from(designer)
                .where(designer.deletedAt.isNull, designerId?.let(designer.id::eq)).fetchOne() ?: 0L)),
            "projects" to listOf(DashboardStatistic("작품 수", query.select(project.count()).from(project)
                .where(project.deletedAt.isNull, project.designer.deletedAt.isNull,
                    designerId?.let(project.designer.id::eq)).fetchOne() ?: 0L))
        )
        if (designerId != null) return statistics
        statistics["common-images"] = listOf(DashboardStatistic("이미지 수", query.select(commonImage.count()).from(commonImage)
            .where(commonImage.deletedAt.isNull).fetchOne() ?: 0L))
        statistics["professors"] = listOf(DashboardStatistic("교수 수", query.select(professor.count()).from(professor)
            .where(professor.deletedAt.isNull).fetchOne() ?: 0L))
        statistics["guestbooks"] = listOf(DashboardStatistic("방명록 수", query.select(guestbook.count()).from(guestbook)
            .where(guestbook.deletedAt.isNull).fetchOne() ?: 0L))
        statistics["committee-teams"] = listOf(
            DashboardStatistic("팀 수", query.select(committeeTeam.count()).from(committeeTeam)
                .where(committeeTeam.deletedAt.isNull).fetchOne() ?: 0L),
            DashboardStatistic("팀원 수", query.select(committee.count()).from(committee)
                .where(committee.deletedAt.isNull, committee.committeeTeam.deletedAt.isNull).fetchOne() ?: 0L)
        )
        statistics["users"] = listOf(DashboardStatistic("디자이너 계정 수", query.select(user.count()).from(user)
            .where(user.deletedAt.isNull, user.role.eq(UserRole.DESIGNER)).fetchOne() ?: 0L))
        statistics["reports"] = listOf(DashboardStatistic("미확인 리포트", reports.countUnchecked()))
        return statistics
    }
}
