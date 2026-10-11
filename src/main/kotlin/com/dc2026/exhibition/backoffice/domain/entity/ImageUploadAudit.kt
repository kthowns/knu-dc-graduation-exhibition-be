package com.dc2026.exhibition.backoffice.domain.entity

import com.dc2026.exhibition.common.entity.BaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Table

@Entity
@Table(name = "uploaded_files")
class ImageUploadAudit(
    @Column(name = "url", nullable = false, updatable = false)
    val url: String,
    @Column(name = "size_bytes", nullable = false, updatable = false)
    val sizeBytes: Long,
    @Column(name = "content_type", nullable = false, updatable = false, length = 64)
    val contentType: String
) : BaseEntity()
