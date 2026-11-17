package com.dc2026.exhibition.backoffice.infrastructure.persistence.repository

import com.dc2026.exhibition.backoffice.application.repository.ImageUploadAuditRepository
import com.dc2026.exhibition.backoffice.domain.entity.ImageUploadAudit
import org.springframework.data.repository.Repository
import org.springframework.stereotype.Component
import java.util.UUID

interface ImageUploadAuditJpaRepository : Repository<ImageUploadAudit, UUID> {
    fun saveAndFlush(audit: ImageUploadAudit): ImageUploadAudit
}

@Component
class ImageUploadAuditRepositoryImpl(private val repository: ImageUploadAuditJpaRepository) : ImageUploadAuditRepository {
    override fun save(audit: ImageUploadAudit) { repository.saveAndFlush(audit) }
}
