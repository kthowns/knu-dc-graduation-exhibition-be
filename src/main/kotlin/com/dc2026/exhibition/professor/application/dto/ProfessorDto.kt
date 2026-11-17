package com.dc2026.exhibition.professor.application.dto

import com.dc2026.exhibition.professor.domain.model.ProfessorContactType
import java.time.Instant
import java.util.UUID


data class ProfessorResult(
    val id: UUID,
    val name: String,
    val campus: String,
    val labAddress: String,
    val contacts: List<ProfessorContactResult> = emptyList(),
    val createdAt: Instant,
    val priority: Long,
    val profileImageUrl: String?,
    val primaryMajor: String?,
    val secondaryMajor: String?
)

data class ProfessorContactResult(
    val id: UUID,
    val professorId: UUID,
    val contactType: ProfessorContactType,
    val contactValue: String,
    val createdAt: Instant
)
