package com.dc2026.exhibition.committee.presentation.controller

import com.dc2026.exhibition.committee.presentation.dto.CommitteeMemberResponse
import com.dc2026.exhibition.committee.presentation.dto.CommitteeTeamResponse
import com.dc2026.exhibition.common.dto.ApiResponse
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.util.UUID
import com.dc2026.exhibition.committee.application.service.CommitteeService

@RestController
@RequestMapping("/api/v1/committee-teams")
class CommitteeController(private val service: CommitteeService) {

    @GetMapping
    fun getCommitteeTeams(): ResponseEntity<ApiResponse<List<CommitteeTeamResponse>>> {
        return ApiResponse.ok(data = service.getTeams())
    }

    @GetMapping("/{teamId}/members")
    fun getCommitteeMembers(
        @PathVariable teamId: UUID
    ): ResponseEntity<ApiResponse<List<CommitteeMemberResponse>>> {
        return ApiResponse.ok(data = service.getMembers(teamId))
    }
}
