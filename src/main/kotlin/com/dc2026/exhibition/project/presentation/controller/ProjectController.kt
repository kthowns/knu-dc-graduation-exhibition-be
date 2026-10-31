package com.dc2026.exhibition.project.presentation.controller

import com.dc2026.exhibition.common.dto.ApiResponse
import com.dc2026.exhibition.common.dto.PageResponse
import com.dc2026.exhibition.project.domain.model.ProjectType
import com.dc2026.exhibition.project.presentation.dto.ProjectDetailResponse
import com.dc2026.exhibition.project.presentation.dto.ProjectFileResponse
import com.dc2026.exhibition.project.presentation.dto.ProjectSummaryResponse
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.util.UUID
import com.dc2026.exhibition.project.application.service.ProjectService

@RestController
@RequestMapping("/api/v1/projects")
class ProjectController(private val service: ProjectService) {

    @GetMapping
    fun getProjects(
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int,
        @RequestParam(required = false) designerId: UUID?,
        @RequestParam(required = false) type: ProjectType?,
        @RequestParam(defaultValue = "title,asc") sort: String,
        @RequestParam(required = false) keyword: String?,
        @RequestParam(required = false) hashtagId: UUID?
    ): ResponseEntity<ApiResponse<PageResponse<ProjectSummaryResponse>>> {
        return ApiResponse.ok(data = service.getProjects(page, size, designerId, type, sort, keyword, hashtagId))
    }

    @GetMapping("/{projectId}")
    fun getProject(
        @PathVariable projectId: UUID
    ): ResponseEntity<ApiResponse<ProjectDetailResponse>> {
        return ApiResponse.ok(data = service.getPublicProject(projectId))
    }

    @GetMapping("/{projectId}/files")
    fun getProjectFiles(
        @PathVariable projectId: UUID
    ): ResponseEntity<ApiResponse<List<ProjectFileResponse>>> {
        return ApiResponse.ok(data = service.getFiles(projectId))
    }
}
