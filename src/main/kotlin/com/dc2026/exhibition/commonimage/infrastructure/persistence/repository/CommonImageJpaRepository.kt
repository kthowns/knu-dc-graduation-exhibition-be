package com.dc2026.exhibition.commonimage.infrastructure.persistence.repository

import com.dc2026.exhibition.commonimage.domain.entity.CommonImage
import org.springframework.data.repository.Repository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.util.UUID

interface CommonImageJpaRepository : Repository<CommonImage, UUID> {
    @Modifying(flushAutomatically = true)
    @Query(value = """
        INSERT INTO common_images (id, name, url, type, priority, created_at, created_by)
        SELECT :id, :name, :url, :type, COALESCE(MAX(priority), 0) + 1, CURRENT_TIMESTAMP, :createdBy
        FROM common_images WHERE type = :type AND deleted_at IS NULL
    """, nativeQuery = true)
    fun insert(
        @Param("id") id: UUID,
        @Param("name") name: String,
        @Param("url") url: String,
        @Param("type") type: String,
        @Param("createdBy") createdBy: UUID
    ): Int
    fun flush()
}
