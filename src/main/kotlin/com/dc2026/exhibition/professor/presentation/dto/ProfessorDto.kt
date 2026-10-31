package com.dc2026.exhibition.professor.presentation.dto

import com.dc2026.exhibition.professor.domain.model.ProfessorContactType
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
import java.time.Instant
import java.util.UUID

data class CreateProfessorRequest(
    @field:NotBlank(message = "이름을 입력해주세요.")
    @field:Size(max = 255, message = "이름은 255자 이하로 입력해주세요.")
    val name: String,
    @field:NotBlank(message = "캠퍼스를 입력해주세요.")
    @field:Size(max = 255, message = "캠퍼스는 255자 이하로 입력해주세요.")
    val campus: String,
    @field:NotBlank(message = "연구실 주소를 입력해주세요.")
    @field:Size(max = 255, message = "연구실 주소는 255자 이하로 입력해주세요.")
    val labAddress: String,
    @field:Size(max = 255) val profileImageUrl: String? = null,
    @field:NotBlank
    @field:Size(max = 64) val primaryMajor: String? = null,
    @field:Size(max = 64) val secondaryMajor: String? = null
)

data class UpdateProfessorRequest(
    @field:NotBlank(message = "이름을 입력해주세요.")
    @field:Size(max = 255, message = "이름은 255자 이하로 입력해주세요.")
    val name: String,
    @field:NotBlank(message = "캠퍼스를 입력해주세요.")
    @field:Size(max = 255, message = "캠퍼스는 255자 이하로 입력해주세요.")
    val campus: String,
    @field:NotBlank(message = "연구실 주소를 입력해주세요.")
    @field:Size(max = 255, message = "연구실 주소는 255자 이하로 입력해주세요.")
    val labAddress: String,
    @field:Size(max = 255) val profileImageUrl: String? = null,
    @field:NotBlank
    @field:Size(max = 64) val primaryMajor: String? = null,
    @field:Size(max = 64) val secondaryMajor: String? = null
)

data class CreateProfessorContactRequest(
    @field:NotNull(message = "연락처 타입을 입력해주세요. (PHONE, EMAIL, INSTAGRAM)")
    val contactType: ProfessorContactType,
    @field:NotBlank(message = "값을 입력해주세요.")
    @field:Size(max = 255, message = "연락처는 255자 이하로 입력해주세요.")
    val contactValue: String
)

data class UpdateProfessorContactRequest(
    @field:NotNull(message = "연락처 타입을 입력해주세요.")
    val contactType: ProfessorContactType,
    @field:NotBlank(message = "값을 입력해주세요.")
    @field:Size(max = 255, message = "연락처는 255자 이하로 입력해주세요.")
    val contactValue: String
)

data class ProfessorResponse(
    val id: UUID,
    val name: String,
    val campus: String,
    val labAddress: String,
    val contacts: List<ProfessorContactResponse> = emptyList(),
    val createdAt: Instant,
    val priority: Long,
    val profileImageUrl: String?,
    val primaryMajor: String?,
    val secondaryMajor: String?
) {
    constructor(id: UUID, name: String, campus: String, labAddress: String, contacts: Set<ProfessorContactResponse>,
                createdAt: Instant, priority: Long, profileImageUrl: String?, primaryMajor: String?, secondaryMajor: String?) :
        this(id, name, campus, labAddress, contacts.toList(), createdAt, priority, profileImageUrl, primaryMajor, secondaryMajor)

    constructor(id: UUID, name: String, campus: String, labAddress: String, createdAt: Instant, priority: Long, profileImageUrl: String?, primaryMajor: String?, secondaryMajor: String?) :
        this(id, name, campus, labAddress, emptyList(), createdAt, priority, profileImageUrl, primaryMajor, secondaryMajor)
}

data class ProfessorContactResponse(
    val id: UUID,
    val professorId: UUID,
    val contactType: ProfessorContactType,
    val contactValue: String,
    val createdAt: Instant
)
