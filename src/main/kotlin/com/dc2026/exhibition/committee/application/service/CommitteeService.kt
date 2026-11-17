package com.dc2026.exhibition.committee.application.service

import com.dc2026.exhibition.committee.application.repository.CommitteeRepository
import com.dc2026.exhibition.committee.domain.exception.CommitteeErrorCode
import com.dc2026.exhibition.committee.domain.model.CommitteeMemberType
import com.dc2026.exhibition.committee.domain.entity.Committee
import com.dc2026.exhibition.committee.domain.entity.CommitteeTeam
import com.dc2026.exhibition.committee.application.dto.*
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
    fun getTeams(): List<CommitteeTeamResult> = repository.findTeamResponses()

    fun getTeam(id: UUID): CommitteeTeamResult = repository.findTeamResponse(id) ?: notFound()
    fun getMembers(teamId: UUID): List<CommitteeMemberResult> {
        return repository.findMemberResponses(teamId) ?: notFound()
    }

    @Transactional @PreAuthorize("hasRole('ADMIN')")
    fun createTeam(name: String): CommitteeTeamResult {
        validateName(name)
        checkTeamName(name)
        return persist { repository.saveAndFlush(CommitteeTeam(name)).response(emptyList()) }
    }

    @Transactional @PreAuthorize("hasRole('ADMIN')")
    fun updateTeam(id: UUID, name: String): CommitteeTeamResult {
        val team = activeTeamForUpdate(id)
        validateName(name)
        checkTeamName(name, id)
        team.name = name
        persist { repository.flush() }
        return repository.findTeamResponse(id) ?: notFound()
    }

    @Transactional @PreAuthorize("hasRole('ADMIN')")
    fun deleteTeam(id: UUID, actorId: UUID) {
        val team = activeTeamForUpdate(id)
        repository.findActiveMembers(listOf(id)).forEach { it.delete(actorId) }
        team.delete(actorId)
    }

    @Transactional @PreAuthorize("hasRole('ADMIN')")
    fun createMember(teamId: UUID, name: String, type: CommitteeMemberType): CommitteeMemberResult {
        val team = activeTeamForUpdate(teamId)
        validateName(name)
        checkMember(teamId, name, type)
        return persist { repository.saveAndFlush(Committee(team, name, type)).response() }
    }

    @Transactional @PreAuthorize("hasRole('ADMIN')")
    fun updateMember(teamId: UUID, memberId: UUID, name: String, type: CommitteeMemberType): CommitteeMemberResult {
        activeTeamForUpdate(teamId)
        val member = repository.findActiveMember(teamId, memberId) ?: notFound()
        validateName(name)
        checkMember(teamId, name, type, memberId)
        member.name = name
        member.type = type
        persist { repository.flush() }
        return member.response()
    }

    @Transactional @PreAuthorize("hasRole('ADMIN')")
    fun deleteMember(teamId: UUID, memberId: UUID, actorId: UUID) {
        activeTeamForUpdate(teamId)
        val member = repository.findActiveMember(teamId, memberId) ?: notFound()
        member.delete(actorId)
    }

    private fun activeTeamForUpdate(id: UUID) =
        repository.findActiveForUpdate(id) ?: notFound()

    private fun validateName(name: String) {
        if (name.isBlank() || name.length > 32) throw BusinessException(CommonErrorCode.BAD_REQUEST)
    }

    private fun checkTeamName(name: String, excludingId: UUID? = null) {
        if (repository.existsActiveTeam(name, excludingId)) throw BusinessException(CommitteeErrorCode.DUPLICATE_TEAM)
    }

    private fun checkMember(teamId: UUID, name: String, type: CommitteeMemberType, excludingId: UUID? = null) {
        val others = repository.findMemberResponses(listOf(teamId)).filter { it.id != excludingId }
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
    private fun CommitteeTeam.response(members: List<Committee>) = CommitteeTeamResult(
        requireNotNull(id), name, members.map { it.response() }, requireNotNull(createdAt)
    )
    private fun Committee.response() = CommitteeMemberResult(
        requireNotNull(id), requireNotNull(committeeTeam.id), name, type, requireNotNull(createdAt)
    )
}
