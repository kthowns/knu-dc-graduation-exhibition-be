package com.dc2026.exhibition.guestbook.presentation.controller

import com.dc2026.exhibition.common.dto.ApiResponse
import com.dc2026.exhibition.common.dto.PageResponse
import com.dc2026.exhibition.guestbook.application.dto.GuestbookResult
import com.dc2026.exhibition.guestbook.presentation.dto.CreateGuestbookRequest
import com.dc2026.exhibition.guestbook.application.service.GuestbookService
import jakarta.validation.Valid
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/guestbooks")
class GuestbookController(private val service: GuestbookService) {

    @GetMapping
    fun getGuestbooks(
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int,
        @RequestParam(defaultValue = "createdAt,desc") sort: String
    ): ResponseEntity<ApiResponse<PageResponse<GuestbookResult>>> {
        return ApiResponse.ok(data = service.getGuestbooks(page, size, sort))
    }

    @PostMapping
    fun create(@Valid @RequestBody request: CreateGuestbookRequest): ResponseEntity<ApiResponse<GuestbookResult>> =
        ApiResponse.created(data = service.create(request.authorName, request.content))
}
