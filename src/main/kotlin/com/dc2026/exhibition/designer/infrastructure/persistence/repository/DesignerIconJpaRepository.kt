package com.dc2026.exhibition.designer.infrastructure.persistence.repository

import com.dc2026.exhibition.designer.domain.entity.DesignerIcon
import org.springframework.data.repository.Repository
import java.util.UUID

interface DesignerIconJpaRepository : Repository<DesignerIcon, UUID> {
    fun saveAndFlush(entity: DesignerIcon): DesignerIcon
}
