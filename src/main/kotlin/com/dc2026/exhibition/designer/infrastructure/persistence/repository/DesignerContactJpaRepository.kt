package com.dc2026.exhibition.designer.infrastructure.persistence.repository

import com.dc2026.exhibition.designer.domain.entity.DesignerContact
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface DesignerContactJpaRepository : JpaRepository<DesignerContact, UUID> {
    fun findAllByDesignerIdInAndDeletedAtIsNullOrderByCreatedAtAscIdAsc(designerIds: Collection<UUID>): List<DesignerContact>
    fun findByIdAndDesignerIdAndDeletedAtIsNull(id: UUID, designerId: UUID): DesignerContact?
}
