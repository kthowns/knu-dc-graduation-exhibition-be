package com.dc2026.exhibition.guestbook.presentation.controller

import com.dc2026.exhibition.common.dto.ApiResponse
import com.dc2026.exhibition.common.dto.PageResponse
import com.dc2026.exhibition.guestbook.presentation.dto.CreateGuestbookRequest
import com.dc2026.exhibition.guestbook.presentation.dto.GuestbookResponse
import com.dc2026.exhibition.guestbook.presentation.dto.UpdateGuestbookRequest
import jakarta.validation.Valid
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@RequestMapping("/api/v1/admin/guestbooks")
@PreAuthorize("hasRole('ADMIN')")
class AdminGuestbookController {

    @GetMapping
    fun getGuestbooks(
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int,
        @RequestParam(defaultValue = "createdAt,desc") sort: String
    ): ResponseEntity<ApiResponse<PageResponse<GuestbookResponse>>> {
        return ApiResponse.ok()
    }

    @PostMapping
    fun createGuestbook(
        @RequestBody @Valid request: CreateGuestbookRequest
    ): ResponseEntity<ApiResponse<GuestbookResponse>> {
        return ApiResponse.created()
    }

    @PutMapping("/{guestbookId}")
    fun updateGuestbook(
        @PathVariable guestbookId: UUID,
        @RequestBody @Valid request: UpdateGuestbookRequest
    ): ResponseEntity<ApiResponse<GuestbookResponse>> {
        return ApiResponse.ok()
    }

    @DeleteMapping("/{guestbookId}")
    fun deleteGuestbook(
        @PathVariable guestbookId: UUID
    ): ResponseEntity<Void> {
        return ResponseEntity.noContent().build()
    }
}
