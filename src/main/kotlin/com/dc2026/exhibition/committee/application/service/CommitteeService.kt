package com.dc2026.exhibition.committee.application.service

import com.dc2026.exhibition.committee.application.repository.CommitteeRepository
import com.dc2026.exhibition.committee.domain.exception.CommitteeErrorCode
import com.dc2026.exhibition.committee.domain.model.CommitteeMemberType
import com.dc2026.exhibition.committee.entity.Committee
import com.dc2026.exhibition.committee.entity.CommitteeTeam
import com.dc2026.exhibition.committee.presentation.dto.*
import com.dc2026.exhibition.common.exception.BusinessException
import com.dc2026.exhibition.common.exception.CommonErrorCode
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
@Transactional(readOnly = true)
class CommitteeService(private val repository: CommitteeRepository) {
    fun getTeams(): List<CommitteeTeamResponse> {
        val teams = repository.findActiveTeams()
        val members = repository.findActiveMembers(teams.map { requireNotNull(it.id) }).groupBy { it.committeeTeam.id }
        return teams.map { it.response(members[it.id].orEmpty()) }
    }

    fun getTeam(id: UUID): CommitteeTeamResponse = activeTeam(id).response(repository.findActiveMembers(listOf(id)))
    fun getMembers(teamId: UUID): List<CommitteeMemberResponse> {
        activeTeam(teamId)
        return repository.findActiveMembers(listOf(teamId)).map { it.response() }
    }

    @Transactional @PreAuthorize("hasRole('ADMIN')")
    fun createTeam(request: CreateCommitteeTeamRequest): CommitteeTeamResponse {
        validateName(request.name)
        checkTeamName(request.name)
        return persist { repository.saveAndFlush(CommitteeTeam(request.name)).response(emptyList()) }
    }

    @Transactional @PreAuthorize("hasRole('ADMIN')")
    fun updateTeam(id: UUID, request: UpdateCommitteeTeamRequest): CommitteeTeamResponse {
        val team = activeTeam(id, forUpdate = true)
        validateName(request.name)
        checkTeamName(request.name, id)
        team.name = request.name
        persist { repository.flush() }
        return team.response(repository.findActiveMembers(listOf(id)))
    }

    @Transactional @PreAuthorize("hasRole('ADMIN')")
    fun deleteTeam(id: UUID, actorId: UUID) {
        val team = activeTeam(id, forUpdate = true)
        repository.findActiveMembers(listOf(id)).forEach { it.delete(actorId) }
        team.delete(actorId)
    }

    @Transactional @PreAuthorize("hasRole('ADMIN')")
    fun createMember(teamId: UUID, request: CreateCommitteeMemberRequest): CommitteeMemberResponse {
        val team = activeTeam(teamId, forUpdate = true)
        validateName(request.name)
        checkMember(teamId, request.name, request.type)
        return persist { repository.saveAndFlush(Committee(team, request.name, request.type)).response() }
    }

    @Transactional @PreAuthorize("hasRole('ADMIN')")
    fun updateMember(teamId: UUID, memberId: UUID, request: UpdateCommitteeMemberRequest): CommitteeMemberResponse {
        activeTeam(teamId, forUpdate = true)
        val member = repository.findActiveMember(teamId, memberId) ?: notFound()
        validateName(request.name)
        checkMember(teamId, request.name, request.type, memberId)
        member.name = request.name
        member.type = request.type
        persist { repository.flush() }
        return member.response()
    }

    @Transactional @PreAuthorize("hasRole('ADMIN')")
    fun deleteMember(teamId: UUID, memberId: UUID, actorId: UUID) {
        activeTeam(teamId, forUpdate = true)
        val member = repository.findActiveMember(teamId, memberId) ?: notFound()
        member.delete(actorId)
    }

    private fun activeTeam(id: UUID, forUpdate: Boolean = false) =
        (if (forUpdate) repository.findActiveForUpdate(id) else repository.findActiveTeam(id)) ?: notFound()

    private fun validateName(name: String) {
        if (name.isBlank() || name.length > 32) throw BusinessException(CommonErrorCode.BAD_REQUEST)
    }

    private fun checkTeamName(name: String, excludingId: UUID? = null) {
        if (repository.existsActiveTeam(name, excludingId)) throw BusinessException(CommitteeErrorCode.DUPLICATE_TEAM)
    }

    private fun checkMember(teamId: UUID, name: String, type: CommitteeMemberType, excludingId: UUID? = null) {
        val others = repository.findActiveMembers(listOf(teamId)).filter { it.id != excludingId }
        if (others.any { it.name == name }) throw BusinessException(CommitteeErrorCode.DUPLICATE_MEMBER)
        if (type == CommitteeMemberType.LEADER && others.any { it.type == CommitteeMemberType.LEADER })
            throw BusinessException(CommitteeErrorCode.LEADER_EXISTS)
    }

    private fun <T> persist(action: () -> T): T = try { action() } catch (exception: DataIntegrityViolationException) {
        val causes = generateSequence<Throwable>(exception) { it.cause }.mapNotNull { it.message }.toList()
        val error = when {
            causes.any { "uk_committees_active_leader" in it } -> CommitteeErrorCode.LEADER_EXISTS
            causes.any { "uk_committees_committee_team_id_name" in it } -> CommitteeErrorCode.DUPLICATE_MEMBER
            causes.any { "uk_committee_teams_name" in it } -> CommitteeErrorCode.DUPLICATE_TEAM
            else -> throw exception
        }
        throw BusinessException(error)
    }

    private fun notFound(): Nothing = throw BusinessException(CommonErrorCode.RESOURCE_NOT_FOUND)
    private fun CommitteeTeam.response(members: List<Committee>) = CommitteeTeamResponse(
        requireNotNull(id), name, members.map { it.response() }, requireNotNull(createdAt)
    )
    private fun Committee.response() = CommitteeMemberResponse(
        requireNotNull(id), requireNotNull(committeeTeam.id), name, type, requireNotNull(createdAt)
    )
}
