package com.dc2026.exhibition.committee.presentation.dto

import com.dc2026.exhibition.committee.domain.model.CommitteeMemberType
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import java.time.Instant
import java.util.UUID

data class CreateCommitteeTeamRequest(
    @NotBlank(message = "이름을 작성해주세요.")
    val name: String
)

data class UpdateCommitteeTeamRequest(
    @NotBlank(message = "이름을 작성해주세요.")
    val name: String
)

data class CreateCommitteeMemberRequest(
    @NotBlank(message = "이름을 작성해주세요.")
    val name: String,
    @NotNull(message = "형태를 작성해주세요. (LEADER, MEMBER)")
    val type: CommitteeMemberType
)

data class UpdateCommitteeMemberRequest(
    @NotBlank(message = "이름을 작성해주세요.")
    val name: String,
    @NotNull
    val type: CommitteeMemberType
)

data class CommitteeTeamResponse(
    val id: UUID,
    val name: String,
    val members: List<CommitteeMemberResponse>? = null,
    val createdAt: Instant
)

data class CommitteeMemberResponse(
    val id: UUID,
    val committeeTeamId: UUID,
    val name: String,
    val type: CommitteeMemberType,
    val createdAt: Instant
)