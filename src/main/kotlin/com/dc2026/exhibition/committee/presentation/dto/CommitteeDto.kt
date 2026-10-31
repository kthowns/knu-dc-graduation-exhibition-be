package com.dc2026.exhibition.committee.presentation.dto

import com.dc2026.exhibition.committee.domain.model.CommitteeMemberType
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
import java.time.Instant
import java.util.UUID

data class CreateCommitteeTeamRequest(
    @field:NotBlank(message = "이름을 작성해주세요.")
    @field:Size(max = 32, message = "이름은 32자 이하로 입력해주세요.")
    val name: String
)

data class UpdateCommitteeTeamRequest(
    @field:NotBlank(message = "이름을 작성해주세요.")
    @field:Size(max = 32, message = "이름은 32자 이하로 입력해주세요.")
    val name: String
)

data class CreateCommitteeMemberRequest(
    @field:NotBlank(message = "이름을 작성해주세요.")
    @field:Size(max = 32, message = "이름은 32자 이하로 입력해주세요.")
    val name: String,
    @field:NotNull(message = "형태를 작성해주세요. (LEADER, MEMBER)")
    val type: CommitteeMemberType
)

data class UpdateCommitteeMemberRequest(
    @field:NotBlank(message = "이름을 작성해주세요.")
    @field:Size(max = 32, message = "이름은 32자 이하로 입력해주세요.")
    val name: String,
    @field:NotNull
    val type: CommitteeMemberType
)

data class CommitteeTeamResponse(
    val id: UUID,
    val name: String,
    val members: List<CommitteeMemberResponse> = emptyList(),
    val createdAt: Instant
) {
    constructor(id: UUID, name: String, members: Set<CommitteeMemberResponse>, createdAt: Instant) :
        this(id, name, members.toList(), createdAt)

    constructor(id: UUID, name: String, createdAt: Instant) : this(id, name, emptyList(), createdAt)
}

data class CommitteeMemberResponse(
    val id: UUID,
    val committeeTeamId: UUID,
    val name: String,
    val type: CommitteeMemberType,
    val createdAt: Instant
)
