package com.dc2026.exhibition.committee.application.repository

import com.dc2026.exhibition.committee.entity.Committee
import com.dc2026.exhibition.committee.entity.CommitteeTeam
import java.util.UUID
import com.dc2026.exhibition.committee.presentation.dto.CommitteeTeamResponse
import com.dc2026.exhibition.committee.presentation.dto.CommitteeMemberResponse

interface CommitteeRepository {
    fun findTeamResponses(): List<CommitteeTeamResponse>
    fun findTeamResponse(id: UUID): CommitteeTeamResponse?
    fun findMemberResponses(teamIds: Collection<UUID>): List<CommitteeMemberResponse>
    fun findMemberResponses(teamId: UUID): List<CommitteeMemberResponse>?
    fun findActiveTeam(id: UUID): CommitteeTeam?
    fun findActiveForUpdate(id: UUID): CommitteeTeam?
    fun existsActiveTeam(name: String, excludingId: UUID?): Boolean
    fun existsActiveTeam(id: UUID): Boolean
    fun findActiveMembers(teamIds: Collection<UUID>): List<Committee>
    fun findActiveMember(teamId: UUID, memberId: UUID): Committee?
    fun saveAndFlush(team: CommitteeTeam): CommitteeTeam
    fun saveAndFlush(member: Committee): Committee
    fun flush()
}
