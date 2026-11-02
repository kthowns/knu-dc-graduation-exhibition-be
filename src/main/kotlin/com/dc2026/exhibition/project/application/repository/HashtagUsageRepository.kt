package com.dc2026.exhibition.project.application.repository

import java.util.UUID

interface HashtagUsageRepository {
    fun findUsedTagIds(designerId: UUID, ids: Collection<UUID>): Set<UUID>
    fun adjustCounts(deltas: Map<UUID, Long>)
}
