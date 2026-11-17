package com.dc2026.exhibition.backoffice.application.service

import com.dc2026.exhibition.auth.application.service.BackofficeAccess
import com.dc2026.exhibition.backoffice.application.repository.DashboardStatisticsRepository
import com.dc2026.exhibition.backoffice.application.repository.SupportReportRepository
import com.dc2026.exhibition.backoffice.application.dto.DashboardStatistic
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
@Transactional(readOnly = true)
class DashboardStatisticsService(
    private val repository: DashboardStatisticsRepository,
    private val access: BackofficeAccess,
    private val reports: SupportReportRepository
) {
    fun find(): Map<String, List<DashboardStatistic>> {
        val designerId = access.queryDesignerId()
        val counts = repository.findCounts(designerId)
        val statistics = linkedMapOf(
            "designers" to listOf(DashboardStatistic("디자이너 수", counts.designers)),
            "projects" to listOf(DashboardStatistic("작품 수", counts.projects))
        )
        if (designerId != null) return statistics

        statistics["common-images"] = listOf(DashboardStatistic("이미지 수", requireNotNull(counts.commonImages)))
        statistics["professors"] = listOf(DashboardStatistic("교수 수", requireNotNull(counts.professors)))
        statistics["guestbooks"] = listOf(DashboardStatistic("방명록 수", requireNotNull(counts.guestbooks)))
        statistics["committee-teams"] = listOf(
            DashboardStatistic("팀 수", requireNotNull(counts.committeeTeams)),
            DashboardStatistic("팀원 수", requireNotNull(counts.committeeMembers))
        )
        statistics["users"] = listOf(DashboardStatistic("디자이너 계정 수", requireNotNull(counts.designerAccounts)))
        statistics["reports"] = listOf(DashboardStatistic("미확인 리포트", reports.countUnchecked()))
        return statistics
    }
}
