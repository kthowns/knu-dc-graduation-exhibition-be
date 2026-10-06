package com.dc2026.exhibition.designer.presentation.controller

import com.dc2026.exhibition.common.dto.ApiResponse
import com.dc2026.exhibition.common.dto.PageResponse
import com.dc2026.exhibition.common.model.AuthUser
import com.dc2026.exhibition.designer.application.service.DesignerService
import com.dc2026.exhibition.designer.domain.model.DesignerMajorType
import com.dc2026.exhibition.designer.presentation.dto.CreateDesignerContactRequest
import com.dc2026.exhibition.designer.presentation.dto.CreateDesignerIconRequest
import com.dc2026.exhibition.designer.presentation.dto.CreateDesignerRequest
import com.dc2026.exhibition.designer.presentation.dto.DesignerContactResponse
import com.dc2026.exhibition.designer.presentation.dto.DesignerIconResponse
import com.dc2026.exhibition.designer.presentation.dto.DesignerResponse
import com.dc2026.exhibition.designer.presentation.dto.UpdateDesignerContactRequest
import com.dc2026.exhibition.designer.presentation.dto.UpdateDesignerIconRequest
import com.dc2026.exhibition.designer.presentation.dto.UpdateDesignerRequest
import jakarta.validation.Valid
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.core.annotation.AuthenticationPrincipal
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
@RequestMapping("/api/v1/admin/designers")
@PreAuthorize("hasRole('ADMIN')")
class AdminDesignerController(
    private val designerService: DesignerService
) {

    @GetMapping
    fun getDesigners(
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int,
        @RequestParam(required = false) majorType: DesignerMajorType?
    ): ResponseEntity<ApiResponse<PageResponse<DesignerResponse>>> {
        return ApiResponse.ok(data = designerService.getDesigners(page, size, majorType))
    }

    @GetMapping("/{designerId}")
    fun getDesigner(
        @PathVariable designerId: UUID
    ): ResponseEntity<ApiResponse<DesignerResponse>> {
        return ApiResponse.ok(data = designerService.getDesigner(designerId))
    }

    @PostMapping
    fun createDesigner(
        @RequestBody @Valid request: CreateDesignerRequest
    ): ResponseEntity<ApiResponse<DesignerResponse>> {
        return ApiResponse.created(data = designerService.createDesigner(request))
    }

    @PutMapping("/{designerId}")
    fun updateDesigner(
        @PathVariable designerId: UUID,
        @RequestBody @Valid request: UpdateDesignerRequest
    ): ResponseEntity<ApiResponse<DesignerResponse>> {
        return ApiResponse.ok(data = designerService.updateDesigner(designerId, request))
    }

    @DeleteMapping("/{designerId}")
    fun deleteDesigner(
        @PathVariable designerId: UUID,
        @AuthenticationPrincipal actor: AuthUser
    ): ResponseEntity<Void> {
        designerService.deleteDesigner(designerId, actor.id)
        return ResponseEntity.noContent().build()
    }

    @GetMapping("/{designerId}/contacts")
    fun getDesignerContacts(
        @PathVariable designerId: UUID
    ): ResponseEntity<ApiResponse<List<DesignerContactResponse>>> {
        return ApiResponse.ok(data = designerService.getDesignerContacts(designerId))
    }

    @PostMapping("/{designerId}/contacts")
    fun createDesignerContact(
        @PathVariable designerId: UUID,
        @RequestBody @Valid request: CreateDesignerContactRequest
    ): ResponseEntity<ApiResponse<DesignerContactResponse>> {
        return ApiResponse.created(data = designerService.createDesignerContact(designerId, request))
    }

    @PutMapping("/{designerId}/contacts/{contactId}")
    fun updateDesignerContact(
        @PathVariable designerId: UUID,
        @PathVariable contactId: UUID,
        @RequestBody @Valid request: UpdateDesignerContactRequest
    ): ResponseEntity<ApiResponse<DesignerContactResponse>> {
        return ApiResponse.ok(data = designerService.updateDesignerContact(designerId, contactId, request))
    }

    @DeleteMapping("/{designerId}/contacts/{contactId}")
    fun deleteDesignerContact(
        @PathVariable designerId: UUID,
        @PathVariable contactId: UUID,
        @AuthenticationPrincipal actor: AuthUser
    ): ResponseEntity<Void> {
        designerService.deleteDesignerContact(designerId, contactId, actor.id)
        return ResponseEntity.noContent().build()
    }

    @GetMapping("/{designerId}/icons")
    fun getDesignerIcons(
        @PathVariable designerId: UUID
    ): ResponseEntity<ApiResponse<List<DesignerIconResponse>>> {
        return ApiResponse.ok(data = designerService.getDesignerIcons(designerId))
    }

    @PostMapping("/{designerId}/icons")
    fun createDesignerIcon(
        @PathVariable designerId: UUID,
        @RequestBody @Valid request: CreateDesignerIconRequest
    ): ResponseEntity<ApiResponse<DesignerIconResponse>> {
        return ApiResponse.created(data = designerService.createDesignerIcon(designerId, request))
    }

    @PutMapping("/{designerId}/icons/{iconId}")
    fun updateDesignerIcon(
        @PathVariable designerId: UUID,
        @PathVariable iconId: UUID,
        @RequestBody @Valid request: UpdateDesignerIconRequest
    ): ResponseEntity<ApiResponse<DesignerIconResponse>> {
        return ApiResponse.ok(data = designerService.updateDesignerIcon(designerId, iconId, request))
    }

    @DeleteMapping("/{designerId}/icons/{iconId}")
    fun deleteDesignerIcon(
        @PathVariable designerId: UUID,
        @PathVariable iconId: UUID,
        @AuthenticationPrincipal actor: AuthUser
    ): ResponseEntity<Void> {
        designerService.deleteDesignerIcon(designerId, iconId, actor.id)
        return ResponseEntity.noContent().build()
    }
}
