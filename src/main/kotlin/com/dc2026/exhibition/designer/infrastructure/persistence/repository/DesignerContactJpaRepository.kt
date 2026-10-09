package com.dc2026.exhibition.designer.infrastructure.persistence.repository

import com.dc2026.exhibition.designer.domain.entity.DesignerContact
import org.springframework.data.repository.Repository
import java.util.UUID

interface DesignerContactJpaRepository : Repository<DesignerContact, UUID> {
    fun saveAndFlush(entity: DesignerContact): DesignerContact
}
