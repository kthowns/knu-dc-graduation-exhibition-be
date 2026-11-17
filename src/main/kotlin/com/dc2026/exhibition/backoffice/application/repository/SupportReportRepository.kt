package com.dc2026.exhibition.backoffice.application.repository

import com.dc2026.exhibition.backoffice.domain.entity.SupportReport
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import java.time.Instant
import java.util.UUID
import com.dc2026.exhibition.backoffice.application.dto.SupportReportResult

interface SupportReportRepository {
    fun save(report: SupportReport)
    fun find(id: UUID): SupportReport?
    fun findPage(pageable: Pageable, checked: Boolean?): Page<SupportReportResult>
    fun countUnchecked(): Long
}
