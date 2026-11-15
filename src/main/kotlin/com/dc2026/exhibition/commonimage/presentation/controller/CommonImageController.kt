package com.dc2026.exhibition.commonimage.presentation.controller

import com.dc2026.exhibition.common.dto.ApiResponse
import com.dc2026.exhibition.commonimage.application.service.CommonImageService
import com.dc2026.exhibition.commonimage.domain.model.CommonImageType
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/v1/common-images")
class CommonImageController(private val service: CommonImageService) {
    @GetMapping("/making-process")
    fun makingProcess(@RequestParam(defaultValue = "0") page: Int, @RequestParam(defaultValue = "20") size: Int) =
        ApiResponse.ok(data = service.list(CommonImageType.MAKING_PROCESS, page, size))

    @GetMapping("/exhibition-view")
    fun exhibitionView(@RequestParam(defaultValue = "0") page: Int, @RequestParam(defaultValue = "20") size: Int) =
        ApiResponse.ok(data = service.list(CommonImageType.EXHIBITION_VIEW, page, size))
}
