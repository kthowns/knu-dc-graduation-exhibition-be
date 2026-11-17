package com.dc2026.exhibition.guestbook.application.dto

import java.time.Instant
import java.util.UUID


data class GuestbookResult(
    val id: UUID,
    val authorName: String,
    val content: String,
    val createdAt: Instant
)

data class AdminGuestbookResult(
    val id: UUID,
    val authorName: String,
    val content: String,
    val createdAt: Instant,
    val deletedAt: Instant?
)
