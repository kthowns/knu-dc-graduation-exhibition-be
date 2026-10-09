package com.dc2026.exhibition.backoffice.presentation.dto

import com.dc2026.exhibition.professor.domain.model.ProfessorContactType
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size

data class ProfessorForm(
    @field:NotBlank(message = "이름을 입력해주세요.")
    @field:Size(max = 255, message = "이름은 255자 이하로 입력해주세요.") var name: String = "",
    @field:NotBlank(message = "캠퍼스를 입력해주세요.")
    @field:Size(max = 255, message = "캠퍼스는 255자 이하로 입력해주세요.") var campus: String = "",
    @field:NotBlank(message = "연구실 주소를 입력해주세요.")
    @field:Size(max = 255, message = "연구실 주소는 255자 이하로 입력해주세요.") var labAddress: String = ""
)

data class ProfessorContactForm(
    @field:NotNull(message = "연락처 종류를 선택해주세요.") var contactType: ProfessorContactType? = null,
    @field:NotBlank(message = "연락처 내용을 입력해주세요.")
    @field:Size(max = 255, message = "연락처는 255자 이하로 입력해주세요.") var contactValue: String = ""
)
