package com.dc2026.exhibition.designer.presentation.dto

import com.dc2026.exhibition.designer.domain.model.DesignerContactType
import com.dc2026.exhibition.designer.domain.model.DesignerIconType
import com.dc2026.exhibition.designer.domain.model.DesignerMajorType
import com.dc2026.exhibition.project.presentation.dto.ProjectSummaryResponse
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
import java.time.Instant
import java.util.UUID

data class DesignerOptionResponse(val id: UUID, val name: String, val majorType: DesignerMajorType)

data class CreateDesignerRequest(
    @field:NotBlank(message = "이름을 입력해주세요.")
    val name: String,
    @field:NotBlank(message = "설명을 입력해주세요.")
    @field:Size(max = 300, message = "소개는 300자 이하로 입력해주세요.") val description: String,
    @field:NotNull(message = "세부 전공을 입력해주세요.")
    val majorType: DesignerMajorType,
    @field:NotBlank(message = "영문 이름을 입력해주세요.")
    @field:Size(max = 64, message = "영문 이름은 64자 이하로 입력해주세요.") val englishName: String
)

data class UpdateDesignerRequest(
    @field:NotBlank(message = "이름을 입력해주세요.")
    val name: String,
    @field:NotBlank(message = "설명을 입력해주세요.")
    @field:Size(max = 300, message = "소개는 300자 이하로 입력해주세요.") val description: String,
    @field:NotNull(message = "세부 전공을 입력해주세요.")
    val majorType: DesignerMajorType,
    @field:NotBlank(message = "영문 이름을 입력해주세요.")
    @field:Size(max = 64, message = "영문 이름은 64자 이하로 입력해주세요.") val englishName: String
)

data class CreateDesignerContactRequest(
    @field:NotNull(message = "연락처 타입을 입력해주세요. (EMAIL, PHONE, INSTAGRAM, ETC)")
    val type: DesignerContactType,
    @field:NotBlank(message = "내용을 입력해주세요.")
    val content: String,
    @field:Size(max = 255, message = "URL은 255자 이하로 입력해주세요.") val url: String? = null
)

data class UpdateDesignerContactRequest(
    @field:NotNull(message = "연락처 타입을 입력해주세요. (EMAIL, PHONE, INSTAGRAM, ETC)")
    val type: DesignerContactType,
    @field:NotBlank(message = "내용을 입력해주세요.")
    val content: String,
    @field:Size(max = 255, message = "URL은 255자 이하로 입력해주세요.") val url: String? = null
)

data class CreateDesignerIconRequest(
    @field:NotBlank(message = "url을 입력해주세요.")
    val url: String,
    @field:NotNull(message = "아이콘 타입을 입력해주세요. BLACK, HOVERED")
    val type: DesignerIconType
)

data class UpdateDesignerIconRequest(
    @field:NotBlank(message = "url을 입력해주세요.")
    val url: String,
    @field:NotNull(message = "아이콘 타입을 입력해주세요.")
    val type: DesignerIconType
)

data class DesignerSummaryResponse(
    val id: UUID,
    val name: String,
    val englishName: String,
    val majorType: DesignerMajorType,
    val icons: List<DesignerIconResponse> = emptyList()
) {
    constructor(id: UUID, name: String, englishName: String, majorType: DesignerMajorType) :
        this(id, name, englishName, majorType, emptyList())
}

data class DesignerResponse(
    val id: UUID,
    val name: String,
    val description: String,
    val majorType: DesignerMajorType,
    val contacts: List<DesignerContactResponse> = emptyList(),
    val icons: List<DesignerIconResponse> = emptyList(),
    val createdAt: Instant,
    val updatedAt: Instant,
    val englishName: String
) {
    constructor(id: UUID, name: String, description: String, majorType: DesignerMajorType,
                contacts: Set<DesignerContactResponse>, icons: Set<DesignerIconResponse>,
                createdAt: Instant, updatedAt: Instant, englishName: String) :
        this(id, name, description, majorType, contacts.toList(), icons.toList(), createdAt, updatedAt, englishName)

    constructor(id: UUID, name: String, description: String, majorType: DesignerMajorType,
                createdAt: Instant, updatedAt: Instant, englishName: String) :
        this(id, name, description, majorType, emptyList(), emptyList(), createdAt, updatedAt, englishName)
}

data class DesignerDetailResponse(
    val id: UUID,
    val name: String,
    val description: String,
    val majorType: DesignerMajorType,
    val contacts: List<DesignerContactResponse> = emptyList(),
    val icons: List<DesignerIconResponse> = emptyList(),
    val createdAt: Instant,
    val updatedAt: Instant,
    val englishName: String,
    val projects: List<ProjectSummaryResponse> = emptyList()
) {
    constructor(
        id: UUID, name: String, description: String, majorType: DesignerMajorType,
        contacts: Set<DesignerContactResponse>, icons: Set<DesignerIconResponse>,
        createdAt: Instant, updatedAt: Instant, englishName: String, projects: Set<ProjectSummaryResponse>
    ) : this(id, name, description, majorType, contacts.toList(), icons.toList(), createdAt, updatedAt, englishName, projects.toList())

    constructor(
        id: UUID, name: String, description: String, majorType: DesignerMajorType,
        createdAt: Instant, updatedAt: Instant, englishName: String, projects: List<ProjectSummaryResponse>
    ) : this(id, name, description, majorType, emptyList(), emptyList(), createdAt, updatedAt, englishName, projects)
}

data class DesignerContactResponse(
    val id: UUID,
    val designerId: UUID,
    val type: DesignerContactType,
    val content: String,
    val createdAt: Instant,
    val url: String? = null
)

data class DesignerIconResponse(
    val id: UUID,
    val designerId: UUID,
    val url: String,
    val type: DesignerIconType,
    val createdAt: Instant
)
