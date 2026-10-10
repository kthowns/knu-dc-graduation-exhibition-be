package com.dc2026.exhibition.project.presentation.controller

import com.dc2026.exhibition.common.dto.ApiResponse
import com.dc2026.exhibition.common.dto.PageResponse
import com.dc2026.exhibition.project.presentation.dto.HashtagResponse
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import com.dc2026.exhibition.project.application.service.ProjectService

@RestController
@RequestMapping("/api/v1/hashtags")
class HashtagController(private val service: ProjectService) {
    @GetMapping
    fun getHashtags(
        @RequestParam(required = false) keyword: String?,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int
    ): ResponseEntity<ApiResponse<PageResponse<HashtagResponse>>> {
        return ApiResponse.ok(data = service.getHashtags(page, size, keyword))
    }
}
