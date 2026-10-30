package com.dc2026.exhibition.project.application.service

import com.dc2026.exhibition.project.presentation.dto.ProjectSummaryResponse
import java.util.UUID

interface DesignerProjectQuery {
    fun findProjectSummaries(designerId: UUID): List<ProjectSummaryResponse>
}
