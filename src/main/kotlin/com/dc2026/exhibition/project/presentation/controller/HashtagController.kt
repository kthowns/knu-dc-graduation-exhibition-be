package com.dc2026.exhibition.project.presentation.controller

import com.dc2026.exhibition.common.dto.ApiResponse
import com.dc2026.exhibition.common.dto.PageResponse
import com.dc2026.exhibition.project.presentation.dto.HashtagResponse
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/hashtags")
class HashtagController {
    @GetMapping
    fun getHashtags(
        @RequestParam(required = false) keyword: String?
    ): ResponseEntity<ApiResponse<PageResponse<HashtagResponse>>> {
        return ApiResponse.ok()
    }
}
