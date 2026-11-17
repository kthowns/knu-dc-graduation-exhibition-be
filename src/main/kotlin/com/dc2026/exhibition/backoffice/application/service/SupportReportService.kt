package com.dc2026.exhibition.backoffice.application.service

import com.dc2026.exhibition.backoffice.domain.entity.SupportReport
import com.dc2026.exhibition.common.dto.PageResponse
import com.dc2026.exhibition.common.exception.BusinessException
import com.dc2026.exhibition.common.exception.CommonErrorCode
import org.springframework.data.domain.PageRequest
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID
import com.dc2026.exhibition.backoffice.application.repository.SupportReportRepository
import com.dc2026.exhibition.backoffice.application.dto.SupportReportResult

@Service
@Transactional(readOnly = true)
class SupportReportService(private val repository: SupportReportRepository) {
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN','DESIGNER')")
    fun submit(content: String) {
        val text = content.trim()
        if (text.isBlank() || text.length > 5000) throw BusinessException(CommonErrorCode.BAD_REQUEST)
        repository.save(SupportReport(text))
    }

    @PreAuthorize("hasRole('ADMIN')")
    fun list(page: Int, checked: Boolean?): PageResponse<SupportReportResult> {
        if (page < 0) throw BusinessException(CommonErrorCode.BAD_REQUEST)
        return PageResponse.of(repository.findPage(PageRequest.of(page, 20), checked))
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    fun markChecked(id: UUID) {
        val report = repository.find(id) ?: throw BusinessException(CommonErrorCode.RESOURCE_NOT_FOUND)
        report.markChecked()
    }
}
