package com.dc2026.exhibition.backoffice.application.storage

import com.dc2026.exhibition.backoffice.domain.entity.ImageUploadAudit
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional

@Service
class ImageUploadAuditService(private val repository: ImageUploadAuditRepository) {
    // Return only after this independent DB transaction has committed.
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    fun record(stored: StoredImage, image: ImageFile) {
        repository.save(ImageUploadAudit(stored.url, image.bytes.size.toLong(), image.contentType))
    }
}
