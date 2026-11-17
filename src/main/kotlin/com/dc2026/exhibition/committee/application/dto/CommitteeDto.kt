package com.dc2026.exhibition.committee.application.dto

import com.dc2026.exhibition.committee.domain.model.CommitteeMemberType
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
import java.time.Instant
import java.util.UUID









data class CommitteeTeamResult(
    val id: UUID,
    val name: String,
    val members: List<CommitteeMemberResult> = emptyList(),
    val createdAt: Instant
)

data class CommitteeMemberResult(
    val id: UUID,
    val committeeTeamId: UUID,
    val name: String,
    val type: CommitteeMemberType,
    val createdAt: Instant
)
