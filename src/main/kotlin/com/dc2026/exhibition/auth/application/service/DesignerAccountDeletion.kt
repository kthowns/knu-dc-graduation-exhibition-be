package com.dc2026.exhibition.auth.application.service

import java.util.UUID

interface DesignerAccountDeletion {
    fun deleteByDesigner(designerId: UUID, actorId: UUID)
}
