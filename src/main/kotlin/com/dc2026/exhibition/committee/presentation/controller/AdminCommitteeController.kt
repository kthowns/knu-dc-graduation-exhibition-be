package com.dc2026.exhibition.committee.presentation.controller

import com.dc2026.exhibition.committee.presentation.dto.CommitteeMemberResponse
import com.dc2026.exhibition.committee.presentation.dto.CommitteeTeamResponse
import com.dc2026.exhibition.committee.presentation.dto.CreateCommitteeMemberRequest
import com.dc2026.exhibition.committee.presentation.dto.CreateCommitteeTeamRequest
import com.dc2026.exhibition.committee.presentation.dto.UpdateCommitteeMemberRequest
import com.dc2026.exhibition.committee.presentation.dto.UpdateCommitteeTeamRequest
import com.dc2026.exhibition.common.dto.ApiResponse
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
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@RequestMapping("/api/v1/admin/committee-teams")
@PreAuthorize("hasRole('ADMIN')")
class AdminCommitteeController(
) {

    @GetMapping
    fun getCommitteeTeams(
    ): ResponseEntity<ApiResponse<List<CommitteeTeamResponse>>> {
        return ApiResponse.ok()
    }

    @PostMapping
    fun createCommitteeTeam(
        @RequestBody @Valid request: CreateCommitteeTeamRequest
    ): ResponseEntity<ApiResponse<CommitteeTeamResponse>> {
        return ApiResponse.created()
    }

    @PutMapping("/{teamId}")
    fun updateCommitteeTeam(
        @PathVariable teamId: UUID,
        @RequestBody @Valid request: UpdateCommitteeTeamRequest
    ): ResponseEntity<ApiResponse<CommitteeTeamResponse>> {
        return ApiResponse.ok()
    }

    @DeleteMapping("/{teamId}")
    fun deleteCommitteeTeam(
        @PathVariable teamId: UUID
    ): ResponseEntity<Void> {
        return ResponseEntity.noContent().build()
    }

    @GetMapping("/{teamId}/members")
    fun getCommitteeMembers(
        @PathVariable teamId: UUID
    ): ResponseEntity<ApiResponse<List<CommitteeMemberResponse>>> {
        return ApiResponse.ok()
    }

    @PostMapping("/{teamId}/members")
    fun createCommitteeMember(
        @PathVariable teamId: UUID,
        @RequestBody @Valid request: CreateCommitteeMemberRequest
    ): ResponseEntity<ApiResponse<CommitteeMemberResponse>> {
        return ApiResponse.created()
    }

    @PutMapping("/{teamId}/members/{memberId}")
    fun updateCommitteeMember(
        @PathVariable teamId: UUID,
        @PathVariable memberId: UUID,
        @RequestBody @Valid request: UpdateCommitteeMemberRequest
    ): ResponseEntity<ApiResponse<CommitteeMemberResponse>> {
        return ApiResponse.ok()
    }

    @DeleteMapping("/{teamId}/members/{memberId}")
    fun deleteCommitteeMember(
        @PathVariable teamId: UUID,
        @PathVariable memberId: UUID
    ): ResponseEntity<Void> {
        return ResponseEntity.noContent().build()
    }
}
