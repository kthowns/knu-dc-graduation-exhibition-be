package com.dc2026.exhibition.designer.presentation.controller

import com.dc2026.exhibition.common.dto.ApiResponse
import com.dc2026.exhibition.common.dto.PageResponse
import com.dc2026.exhibition.designer.application.service.DesignerService
import com.dc2026.exhibition.designer.domain.model.DesignerMajorType
import com.dc2026.exhibition.designer.presentation.dto.DesignerContactResponse
import com.dc2026.exhibition.designer.presentation.dto.DesignerIconResponse
import com.dc2026.exhibition.designer.presentation.dto.DesignerDetailResponse
import com.dc2026.exhibition.designer.presentation.dto.DesignerSummaryResponse
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@RequestMapping("/api/v1/designers")
class DesignerController(
    private val designerService: DesignerService
) {

    @GetMapping
    fun getDesigners(
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int,
        @RequestParam(required = false) majorType: DesignerMajorType?,
        @RequestParam(required = false) keyword: String?,
        @RequestParam(defaultValue = "name,asc") sort: String
    ): ResponseEntity<ApiResponse<PageResponse<DesignerSummaryResponse>>> {
        return ApiResponse.ok(data = designerService.getDesignerSummaries(page, size, majorType, keyword, sort))
    }

    @GetMapping("/{designerId}")
    fun getDesigner(
        @PathVariable designerId: UUID
    ): ResponseEntity<ApiResponse<DesignerDetailResponse>> {
        return ApiResponse.ok(data = designerService.getPublicDesigner(designerId))
    }

    @GetMapping("/{designerId}/contacts")
    fun getDesignerContacts(
        @PathVariable designerId: UUID
    ): ResponseEntity<ApiResponse<List<DesignerContactResponse>>> {
        return ApiResponse.ok(data = designerService.getDesignerContacts(designerId))
    }

    @GetMapping("/{designerId}/icons")
    fun getDesignerIcons(
        @PathVariable designerId: UUID
    ): ResponseEntity<ApiResponse<List<DesignerIconResponse>>> {
        return ApiResponse.ok(data = designerService.getDesignerIcons(designerId))
    }
}
