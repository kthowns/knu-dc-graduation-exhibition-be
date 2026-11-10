package com.dc2026.exhibition.backoffice.presentation.dto

import com.dc2026.exhibition.project.domain.model.ProjectType
import com.dc2026.exhibition.project.domain.model.ProjectFileType
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.AssertTrue
import java.util.UUID

data class ProjectForm(
    var designerId: UUID? = null,
    @field:NotBlank(message = "작품명을 입력해주세요.")
    @field:Size(max = 255, message = "작품명은 255자 이하로 입력해주세요.") var title: String = "",
    @field:NotNull(message = "작품 유형을 선택해주세요.") var type: ProjectType? = null,
    @field:NotBlank(message = "본문을 입력해주세요.")
    @field:Size(max = 500, message = "작품 설명은 500자 이하로 입력해주세요.") var content: String = "",
    var hashtags: String = "",
    @field:Valid var files: MutableList<ProjectFileForm> = mutableListOf(),
    @field:Size(max = 255) var thumbnailUrl: String? = null,
    @field:Size(max = 255) var boothImageUrl: String? = null,
    @field:Size(max = 255) var url: String? = null
) {
    @get:AssertTrue(message = "해시태그는 최대 3개, 각 10자 이내로 입력해주세요.")
    val isHashtagsValid: Boolean
        get() {
            val tags = hashtags.split(',').map { it.trim() }.filter { it.isNotBlank() }
            return tags.size <= 3 && tags.all { it.removePrefix("#").length in 1..10 }
        }
}

data class ProjectFileForm(
    @field:NotNull(message = "파일 유형을 선택해주세요.") var fileType: ProjectFileType? = null,
    @field:Min(value = 0, message = "파일 순서는 0 이상이어야 합니다.") var priority: Int = 0,
    @field:NotBlank(message = "이미지를 업로드하거나 YouTube 링크를 입력해주세요.")
    @field:Size(max = 255, message = "파일 URL은 255자 이하로 입력해주세요.") var url: String = ""
) {
    val embedUrl: String? get() = if (fileType == ProjectFileType.VIDEO)
        com.dc2026.exhibition.project.domain.model.YouTubeVideo.parseOrNull(url)?.embedUrl else null
}
