package com.dc2026.exhibition.project.presentation.controller

import com.dc2026.exhibition.common.dto.ApiResponse
import com.dc2026.exhibition.common.dto.PageResponse
import com.dc2026.exhibition.project.domain.model.ProjectType
import com.dc2026.exhibition.project.presentation.dto.CreateProjectRequest
import com.dc2026.exhibition.project.presentation.dto.ProjectDetailResponse
import com.dc2026.exhibition.project.presentation.dto.ProjectFileResponse
import com.dc2026.exhibition.project.presentation.dto.ProjectResponse
import com.dc2026.exhibition.project.presentation.dto.UpdateProjectRequest
import jakarta.validation.Valid
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@RequestMapping("/api/v1/admin/projects")
@PreAuthorize("hasRole('ADMIN')")
class AdminProjectController {

    @GetMapping
    fun getProjects(
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int,
        @RequestParam(required = false) designerId: UUID?,
        @RequestParam(required = false) type: ProjectType?
    ): ResponseEntity<ApiResponse<PageResponse<ProjectResponse>>> {
        return ApiResponse.ok()
    }

    @GetMapping("/{projectId}")
    fun getProject(
        @PathVariable projectId: UUID
    ): ResponseEntity<ApiResponse<ProjectDetailResponse>> {
        return ApiResponse.ok()
    }

    @PostMapping
    fun createProject(
        @RequestBody @Valid request: CreateProjectRequest
    ): ResponseEntity<ApiResponse<ProjectResponse>> {
        return ApiResponse.created()
    }

    @PutMapping("/{projectId}")
    fun updateProject(
        @PathVariable projectId: UUID,
        @RequestBody @Valid request: UpdateProjectRequest
    ): ResponseEntity<ApiResponse<ProjectResponse>> {
        return ApiResponse.ok()
    }

    @DeleteMapping("/{projectId}")
    fun deleteProject(
        @PathVariable projectId: UUID
    ): ResponseEntity<Void> {
        return ResponseEntity.noContent().build()
    }

    @GetMapping("/{projectId}/files")
    fun getProjectFiles(
        @PathVariable projectId: UUID
    ): ResponseEntity<ApiResponse<List<ProjectFileResponse>>> {
        return ApiResponse.ok()
    }
}
