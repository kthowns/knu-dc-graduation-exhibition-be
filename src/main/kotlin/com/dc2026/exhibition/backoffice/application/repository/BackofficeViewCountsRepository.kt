package com.dc2026.exhibition.backoffice.application.repository

import java.util.UUID

interface BackofficeViewCountsRepository {
    fun findDesignerViews(ids: Collection<UUID>): Map<UUID, Long>
    fun findProjectViews(ids: Collection<UUID>): Map<UUID, Long>
}
