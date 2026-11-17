package com.dc2026.exhibition.designer.application.dto

import com.dc2026.exhibition.designer.domain.model.DesignerContactType
import com.dc2026.exhibition.designer.domain.model.DesignerIconType
import com.dc2026.exhibition.designer.domain.model.DesignerMajorType
import com.dc2026.exhibition.project.application.dto.ProjectSummaryResult
import java.time.Instant
import java.util.UUID

data class DesignerOptionResult(val id: UUID, val name: String, val majorType: DesignerMajorType)


data class DesignerSummaryResult(
    val id: UUID,
    val name: String,
    val englishName: String,
    val majorType: DesignerMajorType,
    val icons: List<DesignerIconResult> = emptyList()
)

data class DesignerResult(
    val id: UUID,
    val name: String,
    val description: String,
    val majorType: DesignerMajorType,
    val contacts: List<DesignerContactResult> = emptyList(),
    val icons: List<DesignerIconResult> = emptyList(),
    val createdAt: Instant,
    val updatedAt: Instant,
    val englishName: String
) {
    constructor(
        id: UUID, name: String, description: String, majorType: DesignerMajorType,
        contacts: Set<DesignerContactResult>, icons: Set<DesignerIconResult>,
        createdAt: Instant, updatedAt: Instant, englishName: String
    ) :
            this(id, name, description, majorType, contacts.toList(), icons.toList(), createdAt, updatedAt, englishName)
}

data class DesignerDetailResult(
    val id: UUID,
    val name: String,
    val description: String,
    val majorType: DesignerMajorType,
    val contacts: List<DesignerContactResult> = emptyList(),
    val icons: List<DesignerIconResult> = emptyList(),
    val createdAt: Instant,
    val updatedAt: Instant,
    val englishName: String,
    val projects: List<ProjectSummaryResult> = emptyList()
) {
    constructor(
        id: UUID, name: String, description: String, majorType: DesignerMajorType,
        contacts: Set<DesignerContactResult>, icons: Set<DesignerIconResult>,
        createdAt: Instant, updatedAt: Instant, englishName: String, projects: Set<ProjectSummaryResult>
    ) : this(
        id,
        name,
        description,
        majorType,
        contacts.toList(),
        icons.toList(),
        createdAt,
        updatedAt,
        englishName,
        projects.toList()
    )
}

data class DesignerContactResult(
    val id: UUID,
    val designerId: UUID,
    val type: DesignerContactType,
    val content: String,
    val createdAt: Instant,
    val url: String? = null
)

data class DesignerIconResult(
    val id: UUID,
    val designerId: UUID,
    val url: String,
    val type: DesignerIconType,
    val createdAt: Instant
)
