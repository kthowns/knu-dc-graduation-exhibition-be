package com.dc2026.exhibition.professor.presentation.controller

import com.dc2026.exhibition.common.dto.ApiResponse
import com.dc2026.exhibition.common.dto.PageResponse
import com.dc2026.exhibition.professor.presentation.dto.CreateProfessorContactRequest
import com.dc2026.exhibition.professor.presentation.dto.CreateProfessorRequest
import com.dc2026.exhibition.professor.presentation.dto.ProfessorContactResponse
import com.dc2026.exhibition.professor.presentation.dto.ProfessorResponse
import com.dc2026.exhibition.professor.presentation.dto.UpdateProfessorContactRequest
import com.dc2026.exhibition.professor.presentation.dto.UpdateProfessorRequest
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
@RequestMapping("/api/v1/admin/professors")
@PreAuthorize("hasRole('ADMIN')")
class AdminProfessorController {

    @GetMapping
    fun getProfessors(
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int,
        @RequestParam(required = false) campus: String?
    ): ResponseEntity<ApiResponse<PageResponse<ProfessorResponse>>> {
        return ApiResponse.ok()
    }

    @PostMapping
    fun createProfessor(
        @RequestBody @Valid request: CreateProfessorRequest
    ): ResponseEntity<ApiResponse<ProfessorResponse>> {
        return ApiResponse.created()
    }

    @PutMapping("/{professorId}")
    fun updateProfessor(
        @PathVariable professorId: UUID,
        @RequestBody @Valid request: UpdateProfessorRequest
    ): ResponseEntity<ApiResponse<ProfessorResponse>> {
        return ApiResponse.ok()
    }

    @DeleteMapping("/{professorId}")
    fun deleteProfessor(
        @PathVariable professorId: UUID
    ): ResponseEntity<Void> {
        return ResponseEntity.noContent().build()
    }

    @PostMapping("/{professorId}/contacts")
    fun createProfessorContact(
        @PathVariable professorId: UUID,
        @RequestBody @Valid request: CreateProfessorContactRequest
    ): ResponseEntity<ApiResponse<ProfessorContactResponse>> {
        return ApiResponse.created()
    }

    @PutMapping("/{professorId}/contacts/{contactId}")
    fun updateProfessorContact(
        @PathVariable professorId: UUID,
        @PathVariable contactId: UUID,
        @RequestBody @Valid request: UpdateProfessorContactRequest
    ): ResponseEntity<ApiResponse<ProfessorContactResponse>> {
        return ApiResponse.ok()
    }

    @DeleteMapping("/{professorId}/contacts/{contactId}")
    fun deleteProfessorContact(
        @PathVariable professorId: UUID,
        @PathVariable contactId: UUID
    ): ResponseEntity<Void> {
        return ResponseEntity.noContent().build()
    }
}
