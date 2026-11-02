package com.dc2026.exhibition.backoffice.application.report

import com.dc2026.exhibition.backoffice.domain.entity.SupportReport
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import java.time.Instant
import java.util.UUID

interface SupportReportRepository {
    fun save(report: SupportReport)
    fun find(id: UUID): SupportReport?
    fun findPage(pageable: Pageable, checked: Boolean?): Page<SupportReportResponse>
    fun countUnchecked(): Long
}

data class SupportReportResponse(
    val id: UUID,
    val authorName: String,
    val content: String,
    val checked: Boolean,
    val createdAt: Instant
)
