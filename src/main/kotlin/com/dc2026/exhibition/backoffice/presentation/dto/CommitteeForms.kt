package com.dc2026.exhibition.backoffice.presentation.dto

import com.dc2026.exhibition.committee.domain.model.CommitteeMemberType
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size

data class CommitteeTeamForm(
    @field:NotBlank(message = "팀 이름을 입력해주세요.")
    @field:Size(max = 32, message = "팀 이름은 32자 이하로 입력해주세요.")
    var name: String = ""
)

data class CommitteeMemberForm(
    @field:NotBlank(message = "팀원 이름을 입력해주세요.")
    @field:Size(max = 32, message = "팀원 이름은 32자 이하로 입력해주세요.")
    var name: String = "",
    @field:NotNull(message = "팀원 역할을 선택해주세요.")
    var type: CommitteeMemberType? = null
)
