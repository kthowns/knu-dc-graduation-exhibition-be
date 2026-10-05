package com.dc2026.exhibition.project.presentation.dto

import com.dc2026.exhibition.designer.presentation.dto.DesignerResponse
import com.dc2026.exhibition.project.domain.model.ProjectFileType
import com.dc2026.exhibition.project.domain.model.ProjectType
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.NotNull
import java.time.Instant
import java.util.UUID

data class CreateProjectRequest(
    @NotNull(message = "디자이너를 입력해주세요.")
    val designerId: UUID,
    @NotNull(message = "프로젝트 타입을 입력해주세요. (VISUAL/INDUSTRIAL/DS")
    val type: ProjectType,
    @NotNull(message = "파일 URL 목록을 입력해주세요.")
    val files: List<CreateProjectFileRequest>,
    @NotBlank(message = "내용을 입력해주세요.")
    val content: String,
    @NotNull(message = "해시태그 목록을 입력해주세요.")
    val hashtags: List<String> = emptyList(),
)

data class UpdateProjectRequest(
    @NotNull(message = "프로젝트 타입을 입력해주세요. (VISUAL/INDUSTRIAL/DS")
    val type: ProjectType,
    @NotNull(message = "파일 URL 목록을 입력해주세요.")
    val files: List<CreateProjectFileRequest>,
    @NotBlank(message = "내용을 입력해주세요.")
    val content: String,
    @NotNull(message = "해시태그 목록을 입력해주세요.")
    val hashtags: List<String> = emptyList()
)

data class CreateProjectFileRequest(
    @NotNull(message = "프로젝트 파일 형태를 입력해주세요. (IMAGE/VIDEO)")
    val fileType: ProjectFileType,
    @NotNull(message = "우선순위를 입력해주세요. (0 이상)")
    val priority: Int,
    @NotBlank(message = "파일 url을 입력해주세요.")
    val url: String
)

data class UpdateProjectFileRequest(
    @NotNull(message = "프로젝트 파일 형태를 입력해주세요.")
    val fileType: ProjectFileType,
    @NotNull(message = "우선순위를 입력해주세요.")
    val priority: Int,
    @NotBlank(message = "파일 url을 입력해주세요.")
    val url: String
)

data class UpdateProjectFilesPriorityRequest(
    @NotEmpty(message = "ID 배열을 입력해주세요.")
    val fileIds: List<UUID>
)

data class CreateHashtagRequest(
    @NotBlank(message = "해시태그를 입력해주세요.")
    val name: String
)

data class UpdateHashtagRequest(
    @NotBlank(message = "해시태그를 입력해주세요.")
    val name: String
)

data class ProjectResponse(
    val id: UUID,
    val designer: UUID,
    val designerName: String,
    val type: ProjectType,
    val content: String,
    val views: Long,
    val createdAt: Instant
)

data class ProjectDetailResponse(
    val id: UUID,
    val designer: DesignerResponse,
    val type: ProjectType,
    val content: String,
    val views: Long,
    val hashtags: List<ProjectHashtagResponse> = emptyList(),
    val files: List<ProjectFileResponse> = emptyList(),
    val createdAt: Instant
)

data class ProjectFileResponse(
    val id: UUID,
    val fileType: ProjectFileType,
    val priority: Int,
    val url: String,
    val createdAt: Instant
)

data class ProjectHashtagResponse(
    val id: UUID,
    val hashtagId: UUID,
    val hashtagName: String,
    val createdAt: Instant
)

data class HashtagResponse(
    val id: UUID,
    val name: String,
    val createdAt: Instant
)
