package com.dc2026.exhibition.guestbook.presentation.dto

import jakarta.validation.constraints.NotBlank
import java.time.Instant
import java.util.UUID

data class CreateGuestbookRequest(
    @NotBlank(message = "이름을 입력해주세요.")
    val authorName: String,
    @NotBlank(message = "내용을 입력해주세요.")
    val content: String
)

data class UpdateGuestbookRequest(
    @NotBlank(message = "이름을 입력해주세요.")
    val authorName: String,
    @NotBlank(message = "내용을 입력해주세요.")
    val content: String
)

data class GuestbookResponse(
    val id: UUID,
    val authorName: String,
    val content: String,
    val createdAt: Instant
)
