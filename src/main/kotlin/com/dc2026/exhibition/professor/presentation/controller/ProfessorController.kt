package com.dc2026.exhibition.professor.presentation.controller

import com.dc2026.exhibition.common.dto.ApiResponse
import com.dc2026.exhibition.common.dto.PageResponse
import com.dc2026.exhibition.professor.presentation.dto.ProfessorContactResponse
import com.dc2026.exhibition.professor.presentation.dto.ProfessorResponse
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.bind.annotation.PathVariable
import com.dc2026.exhibition.professor.application.service.ProfessorService
import java.util.UUID

@RestController
@RequestMapping("/api/v1/professors")
class ProfessorController(private val service: ProfessorService) {

    @GetMapping
    fun getProfessors(
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int,
        @RequestParam(required = false) campus: String?
    ): ResponseEntity<ApiResponse<PageResponse<ProfessorResponse>>> {
        return ApiResponse.ok(data = service.getProfessors(page, size, campus))
    }

    @GetMapping("/{professorId}")
    fun getProfessor(@PathVariable professorId: UUID): ResponseEntity<ApiResponse<ProfessorResponse>> =
        ApiResponse.ok(data = service.getProfessor(professorId))

    @GetMapping("/{professorId}/contacts")
    fun getContacts(@PathVariable professorId: UUID): ResponseEntity<ApiResponse<List<ProfessorContactResponse>>> =
        ApiResponse.ok(data = service.getContacts(professorId))
}
