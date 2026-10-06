package com.dc2026.exhibition.designer.infrastructure.persistence.repository

import com.dc2026.exhibition.designer.domain.entity.DesignerIcon
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface DesignerIconJpaRepository : JpaRepository<DesignerIcon, UUID> {
    fun findAllByDesignerIdInAndDeletedAtIsNullOrderByCreatedAtAscIdAsc(designerIds: Collection<UUID>): List<DesignerIcon>
    fun findByIdAndDesignerIdAndDeletedAtIsNull(id: UUID, designerId: UUID): DesignerIcon?
}
