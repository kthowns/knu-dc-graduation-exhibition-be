package com.dc2026.exhibition.project.application.service

import java.util.UUID

/** Project owns the deletion of its files and hashtag links. */
interface DesignerProjectDeletion {
    fun deleteByDesigner(designerId: UUID, deletedBy: UUID)
}
