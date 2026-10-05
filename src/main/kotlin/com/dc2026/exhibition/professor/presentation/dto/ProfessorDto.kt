package com.dc2026.exhibition.professor.presentation.dto

import com.dc2026.exhibition.professor.domain.model.ProfessorContactType
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import java.time.Instant
import java.util.UUID

data class CreateProfessorRequest(
    @NotBlank(message = "이름을 입력해주세요.")
    val name: String,
    @NotBlank(message = "캠퍼스를 입력해주세요.")
    val campus: String,
    @NotBlank(message = "연구실 주소를 입력해주세요.")
    val labAddress: String
)

data class UpdateProfessorRequest(
    @NotBlank(message = "이름을 입력해주세요.")
    val name: String,
    @NotBlank(message = "캠퍼스를 입력해주세요.")
    val campus: String,
    @NotBlank(message = "연구실 주소를 입력해주세요.")
    val labAddress: String
)

data class CreateProfessorContactRequest(
    @NotNull(message = "연락처 타입를 입력해주세요. (PHONE, EMAIL)")
    val contactType: ProfessorContactType,
    @NotBlank(message = "값을 입력해주세요.")
    val contactValue: String
)

data class UpdateProfessorContactRequest(
    @NotNull(message = "연락처 타입을 입력해주세요.")
    val contactType: ProfessorContactType,
    @NotBlank(message = "값을 입력해주세요.")
    val contactValue: String
)

data class ProfessorResponse(
    val id: UUID,
    val name: String,
    val campus: String,
    val labAddress: String,
    val contacts: List<ProfessorContactResponse> = emptyList(),
    val createdAt: Instant
)

data class ProfessorContactResponse(
    val id: UUID,
    val professorId: UUID,
    val contactType: ProfessorContactType,
    val contactValue: String,
    val createdAt: Instant
)