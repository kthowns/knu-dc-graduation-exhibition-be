package com.dc2026.exhibition.project.presentation.controller

import com.dc2026.exhibition.common.dto.ApiResponse
import com.dc2026.exhibition.common.dto.PageResponse
import com.dc2026.exhibition.project.presentation.dto.CreateHashtagRequest
import com.dc2026.exhibition.project.presentation.dto.HashtagResponse
import com.dc2026.exhibition.project.presentation.dto.UpdateHashtagRequest
import jakarta.validation.Valid
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@RequestMapping("/api/v1/admin/hashtags")
@PreAuthorize("hasRole('ADMIN')")
class AdminHashtagController(
) {
    @GetMapping
    fun getHashtags(
        @RequestParam(required = false) keyword: String?
    ): ResponseEntity<ApiResponse<PageResponse<HashtagResponse>>> {
        return ApiResponse.ok()
    }

    @PostMapping
    fun createHashtag(
        @RequestBody @Valid request: CreateHashtagRequest
    ): ResponseEntity<ApiResponse<HashtagResponse>> {
        return ApiResponse.created()
    }

    @PutMapping("/{hashtagId}")
    fun updateHashtag(
        @PathVariable hashtagId: UUID,
        @RequestBody @Valid request: UpdateHashtagRequest
    ): ResponseEntity<ApiResponse<HashtagResponse>> {
        return ApiResponse.ok()
    }

    @DeleteMapping("/{hashtagId}")
    fun deleteHashtag(
        @PathVariable hashtagId: UUID
    ): ResponseEntity<Void> {
        return ResponseEntity.noContent().build()
    }

    @PatchMapping("/{hashtagId}/restore")
    fun restoreHashtag(
        @PathVariable hashtagId: UUID
    ): ResponseEntity<ApiResponse<HashtagResponse>> {
        return ApiResponse.ok()
    }
}
