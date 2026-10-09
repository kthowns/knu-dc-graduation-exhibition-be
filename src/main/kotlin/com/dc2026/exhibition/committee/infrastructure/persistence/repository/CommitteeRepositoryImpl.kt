package com.dc2026.exhibition.committee.infrastructure.persistence.repository

import com.dc2026.exhibition.committee.application.repository.CommitteeRepository
import com.dc2026.exhibition.committee.entity.Committee
import com.dc2026.exhibition.committee.entity.CommitteeTeam
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
class CommitteeRepositoryImpl(
    private val teams: CommitteeTeamJpaRepository,
    private val members: CommitteeMemberJpaRepository
) : CommitteeRepository {
    override fun findActiveTeams() = teams.findAllByDeletedAtIsNullOrderByCreatedAtDescIdDesc()
    override fun findActiveTeam(id: UUID) = teams.findByIdAndDeletedAtIsNull(id)
    override fun findActiveForUpdate(id: UUID) = teams.findActiveForUpdate(id)
    override fun existsActiveTeam(name: String, excludingId: UUID?) =
        if (excludingId == null) teams.existsByNameAndDeletedAtIsNull(name)
        else teams.existsByNameAndDeletedAtIsNullAndIdNot(name, excludingId)
    override fun findActiveMembers(teamIds: Collection<UUID>) =
        if (teamIds.isEmpty()) emptyList() else members.findActiveMembers(teamIds)
    override fun findActiveMember(teamId: UUID, memberId: UUID) = members.findByIdAndCommitteeTeamIdAndDeletedAtIsNull(memberId, teamId)
    override fun saveAndFlush(team: CommitteeTeam) = teams.saveAndFlush(team)
    override fun saveAndFlush(member: Committee) = members.saveAndFlush(member)
    override fun flush() = teams.flush()
}
