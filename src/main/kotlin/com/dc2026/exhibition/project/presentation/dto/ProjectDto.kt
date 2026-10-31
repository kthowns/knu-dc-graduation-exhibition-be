package com.dc2026.exhibition.project.presentation.dto

import com.dc2026.exhibition.designer.presentation.dto.DesignerResponse
import com.dc2026.exhibition.project.domain.model.ProjectFileType
import com.dc2026.exhibition.project.domain.model.ProjectType
import com.dc2026.exhibition.project.domain.model.YouTubeVideo
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.Size
import java.time.Instant
import java.util.UUID

data class CreateProjectRequest(
    val designerId: UUID,
    @field:NotBlank @field:Size(max = 255) val title: String,
    val type: ProjectType,
    @field:Valid val files: List<CreateProjectFileRequest>,
    @field:NotBlank @field:Size(max = 500) val content: String,
    @field:Size(max = 3) val hashtags: List<String> = emptyList(),
    @field:Size(max = 255) val thumbnailUrl: String? = null,
    @field:Size(max = 255) val boothImageUrl: String? = null
)

data class UpdateProjectRequest(
    @field:NotBlank @field:Size(max = 255) val title: String,
    val type: ProjectType,
    @field:Valid val files: List<CreateProjectFileRequest>,
    @field:NotBlank @field:Size(max = 500) val content: String,
    @field:Size(max = 3) val hashtags: List<String> = emptyList(),
    @field:Size(max = 255) val thumbnailUrl: String? = null,
    @field:Size(max = 255) val boothImageUrl: String? = null
)

data class CreateProjectFileRequest(
    val fileType: ProjectFileType,
    @field:Min(0) val priority: Int,
    @field:NotBlank @field:Size(max = 255) val url: String
)

data class UpdateProjectFileRequest(
    val fileType: ProjectFileType,
    @field:Min(0) val priority: Int,
    @field:NotBlank @field:Size(max = 255) val url: String
)

data class UpdateProjectFilesPriorityRequest(@field:NotEmpty val fileIds: List<UUID>)
data class CreateHashtagRequest(@field:NotBlank @field:Size(max = 10) val name: String)
data class UpdateHashtagRequest(@field:NotBlank @field:Size(max = 10) val name: String)

data class ProjectResponse(
    val id: UUID,
    val title: String,
    val designer: UUID,
    val designerName: String,
    val type: ProjectType,
    val content: String,
    val views: Long,
    val createdAt: Instant,
    val thumbnailUrl: String? = null,
    val boothImageUrl: String? = null
)

data class ProjectSummaryResponse(
    val id: UUID,
    val title: String,
    val designerId: UUID,
    val designerName: String,
    val designerEnglishName: String,
    val type: ProjectType,
    val thumbnailUrl: String?,
    val boothImageUrl: String?,
    val createdAt: Instant
)

data class ProjectDetailResponse(
    val id: UUID,
    val title: String,
    val designer: DesignerResponse,
    val type: ProjectType,
    val content: String,
    val views: Long,
    val hashtags: List<ProjectHashtagResponse> = emptyList(),
    val files: List<ProjectFileResponse> = emptyList(),
    val createdAt: Instant,
    val thumbnailUrl: String? = null,
    val boothImageUrl: String? = null
) {
    constructor(id: UUID, title: String, designer: DesignerResponse, type: ProjectType, content: String,
                views: Long, hashtags: Set<ProjectHashtagResponse>, files: Set<ProjectFileResponse>,
                createdAt: Instant, thumbnailUrl: String?, boothImageUrl: String?) :
        this(id, title, designer, type, content, views, hashtags.toList(), files.toList(), createdAt, thumbnailUrl, boothImageUrl)
}

data class ProjectFileResponse(
    val id: UUID,
    val fileType: ProjectFileType,
    val priority: Int,
    val url: String,
    val createdAt: Instant
) {
    val embedUrl: String? get() = if (fileType == ProjectFileType.VIDEO) YouTubeVideo.parseOrNull(url)?.embedUrl else null
}

data class ProjectHashtagResponse(val id: UUID, val hashtagId: UUID, val hashtagName: String, val createdAt: Instant)
data class HashtagResponse(val id: UUID, val name: String, val createdAt: Instant)
