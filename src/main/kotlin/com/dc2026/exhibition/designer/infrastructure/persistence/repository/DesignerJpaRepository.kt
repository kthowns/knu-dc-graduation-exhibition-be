package com.dc2026.exhibition.designer.infrastructure.persistence.repository

import com.dc2026.exhibition.designer.domain.entity.Designer
import com.dc2026.exhibition.designer.domain.model.DesignerMajorType
import jakarta.persistence.LockModeType
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.util.UUID

interface DesignerJpaRepository : JpaRepository<Designer, UUID> {
    fun findAllByDeletedAtIsNull(pageable: Pageable): Page<Designer>
    fun findAllByMajorTypeAndDeletedAtIsNull(majorType: DesignerMajorType, pageable: Pageable): Page<Designer>
    fun findByIdAndDeletedAtIsNull(id: UUID): Designer?
    fun existsByNameAndMajorTypeAndDeletedAtIsNullAndIdNot(name: String, majorType: DesignerMajorType, id: UUID): Boolean
    fun existsByNameAndMajorTypeAndDeletedAtIsNull(name: String, majorType: DesignerMajorType): Boolean

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from Designer d where d.id = :id and d.deletedAt is null")
    fun findActiveForUpdate(@Param("id") id: UUID): Designer?
}
