package com.dc2026.exhibition.project.application.dto

import com.dc2026.exhibition.designer.application.dto.DesignerResult
import com.dc2026.exhibition.project.domain.model.ProjectFileType
import com.dc2026.exhibition.project.domain.model.ProjectType
import com.dc2026.exhibition.project.domain.model.YouTubeVideo
import java.time.Instant
import java.util.UUID


data class ProjectSummaryResult(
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

data class ProjectDetailResult(
    val id: UUID,
    val title: String,
    val designer: DesignerResult,
    val type: ProjectType,
    val content: String,
    val views: Long,
    val hashtags: List<ProjectHashtagResult> = emptyList(),
    val files: List<ProjectFileResult> = emptyList(),
    val createdAt: Instant,
    val thumbnailUrl: String? = null,
    val boothImageUrl: String? = null,
    val url: String? = null
) {
    constructor(
        id: UUID, title: String, designer: DesignerResult, type: ProjectType, content: String,
        views: Long, hashtags: Set<ProjectHashtagResult>, files: Set<ProjectFileResult>,
        createdAt: Instant, thumbnailUrl: String?, boothImageUrl: String?, url: String? = null
    ) :
            this(
                id,
                title,
                designer,
                type,
                content,
                views,
                hashtags.toList(),
                files.toList(),
                createdAt,
                thumbnailUrl,
                boothImageUrl,
                url
            )
}

data class ProjectFileResult(
    val id: UUID,
    val fileType: ProjectFileType,
    val priority: Int,
    val url: String,
    val createdAt: Instant
) {
    val embedUrl: String? get() = if (fileType == ProjectFileType.VIDEO) YouTubeVideo.parseOrNull(url)?.embedUrl else null
}

data class ProjectHashtagResult(val id: UUID, val hashtagId: UUID, val hashtagName: String, val createdAt: Instant)
data class HashtagResult(val id: UUID, val name: String, val createdAt: Instant)
