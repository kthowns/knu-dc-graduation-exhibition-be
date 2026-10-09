package com.dc2026.exhibition.guestbook.presentation.dto

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.time.Instant
import java.util.UUID

data class CreateGuestbookRequest(
    @field:NotBlank(message = "이름을 입력해주세요.")
    @field:Size(max = 10, message = "이름은 10자 이하로 입력해주세요.")
    val authorName: String,
    @field:NotBlank(message = "내용을 입력해주세요.")
    @field:Size(max = 100, message = "내용은 100자 이하로 입력해주세요.")
    val content: String
)

data class GuestbookResponse(
    val id: UUID,
    val authorName: String,
    val content: String,
    val createdAt: Instant
)

data class AdminGuestbookResponse(
    val id: UUID,
    val authorName: String,
    val content: String,
    val createdAt: Instant,
    val deletedAt: Instant?
)
