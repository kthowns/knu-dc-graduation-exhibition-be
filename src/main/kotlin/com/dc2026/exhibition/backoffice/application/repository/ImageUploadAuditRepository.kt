package com.dc2026.exhibition.backoffice.application.repository

import com.dc2026.exhibition.backoffice.domain.entity.ImageUploadAudit

interface ImageUploadAuditRepository {
    fun save(audit: ImageUploadAudit)
}
