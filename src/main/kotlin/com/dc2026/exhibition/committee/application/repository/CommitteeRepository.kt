package com.dc2026.exhibition.committee.application.repository

import com.dc2026.exhibition.committee.domain.entity.Committee
import com.dc2026.exhibition.committee.domain.entity.CommitteeTeam
import java.util.UUID
import com.dc2026.exhibition.committee.application.dto.CommitteeTeamResult
import com.dc2026.exhibition.committee.application.dto.CommitteeMemberResult

interface CommitteeRepository {
    fun findTeamResponses(): List<CommitteeTeamResult>
    fun findTeamResponse(id: UUID): CommitteeTeamResult?
    fun findMemberResponses(teamIds: Collection<UUID>): List<CommitteeMemberResult>
    fun findMemberResponses(teamId: UUID): List<CommitteeMemberResult>?
    fun findActiveForUpdate(id: UUID): CommitteeTeam?
    fun existsActiveTeam(name: String, excludingId: UUID?): Boolean
    fun findActiveMembers(teamIds: Collection<UUID>): List<Committee>
    fun findActiveMember(teamId: UUID, memberId: UUID): Committee?
    fun saveAndFlush(team: CommitteeTeam): CommitteeTeam
    fun saveAndFlush(member: Committee): Committee
    fun flush()
}
