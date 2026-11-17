package com.dc2026.exhibition.backoffice.application.repository

import java.util.UUID

data class DashboardStatisticsCounts(
    val designers: Long,
    val projects: Long,
    val commonImages: Long? = null,
    val professors: Long? = null,
    val guestbooks: Long? = null,
    val committeeTeams: Long? = null,
    val committeeMembers: Long? = null,
    val designerAccounts: Long? = null
)

interface DashboardStatisticsRepository {
    fun findCounts(designerId: UUID?): DashboardStatisticsCounts
}
