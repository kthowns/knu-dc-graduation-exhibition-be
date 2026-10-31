package com.dc2026.exhibition.project.application.repository

import java.util.UUID

interface HashtagUsageRepository {
    fun lockNames(names: Collection<String>)
    fun refreshCounts(ids: Collection<UUID>)
}
