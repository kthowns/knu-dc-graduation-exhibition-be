package com.dc2026.exhibition.backoffice.application.service

import com.dc2026.exhibition.backoffice.domain.entity.ImageUploadAudit
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import com.dc2026.exhibition.backoffice.application.repository.ImageUploadAuditRepository
import com.dc2026.exhibition.backoffice.application.port.StoredImage
import com.dc2026.exhibition.backoffice.application.port.ImageFile

@Service
class ImageUploadAuditService(private val repository: ImageUploadAuditRepository) {
    // 독립된 DB 트랜잭션의 커밋 완료 후 반환
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    fun record(stored: StoredImage, image: ImageFile) {
        repository.save(ImageUploadAudit(stored.url, image.bytes.size.toLong(), image.contentType))
    }
}
