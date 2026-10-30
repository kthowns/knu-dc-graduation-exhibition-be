package com.dc2026.exhibition.project.infrastructure.persistence

import com.dc2026.exhibition.project.application.repository.ProjectRepository
import com.dc2026.exhibition.project.application.service.DesignerProjectQuery
import com.dc2026.exhibition.project.presentation.dto.ProjectSummaryResponse
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class DesignerProjectQueryImpl(private val projects: ProjectRepository) : DesignerProjectQuery {
    override fun findProjectSummaries(designerId: UUID): List<ProjectSummaryResponse> =
        projects.findSummariesByDesignerId(designerId)
}
