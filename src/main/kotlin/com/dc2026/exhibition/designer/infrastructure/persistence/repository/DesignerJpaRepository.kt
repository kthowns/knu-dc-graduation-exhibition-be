package com.dc2026.exhibition.designer.infrastructure.persistence.repository

import com.dc2026.exhibition.designer.domain.entity.Designer
import org.springframework.data.repository.Repository
import java.util.UUID

interface DesignerJpaRepository : Repository<Designer, UUID> {
    fun saveAndFlush(entity: Designer): Designer
    fun flush()
}
