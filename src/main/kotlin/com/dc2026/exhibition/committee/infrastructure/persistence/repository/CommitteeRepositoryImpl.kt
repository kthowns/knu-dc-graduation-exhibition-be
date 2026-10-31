package com.dc2026.exhibition.committee.infrastructure.persistence.repository

import com.dc2026.exhibition.committee.application.repository.CommitteeRepository
import com.dc2026.exhibition.committee.domain.model.CommitteeMemberType
import com.dc2026.exhibition.committee.entity.Committee
import com.dc2026.exhibition.committee.entity.CommitteeTeam
import com.dc2026.exhibition.committee.entity.QCommittee.committee
import com.dc2026.exhibition.committee.entity.QCommitteeTeam.committeeTeam
import com.dc2026.exhibition.committee.presentation.dto.CommitteeTeamResponse
import com.dc2026.exhibition.committee.presentation.dto.CommitteeMemberResponse
import com.querydsl.core.types.Projections
import com.querydsl.core.group.GroupBy
import com.querydsl.core.types.dsl.CaseBuilder
import com.querydsl.jpa.impl.JPAQueryFactory
import jakarta.persistence.LockModeType
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
class CommitteeRepositoryImpl(
    private val query: JPAQueryFactory,
    private val teams: CommitteeTeamJpaRepository,
    private val members: CommitteeMemberJpaRepository
) : CommitteeRepository {
    private val memberProjection = Projections.constructor(CommitteeMemberResponse::class.java,
        committee.id, committee.committeeTeam.id, committee.name, committee.type, committee.createdAt)
    private val teamProjection = Projections.constructor(CommitteeTeamResponse::class.java,
        committeeTeam.id, committeeTeam.name, GroupBy.set(memberProjection.skipNulls()), committeeTeam.createdAt)
    private val leaderFirst = CaseBuilder().`when`(committee.type.eq(CommitteeMemberType.LEADER)).then(0).otherwise(1).asc()

    private fun responseQuery() = query.from(committeeTeam)
        .leftJoin(committee).on(committee.committeeTeam.id.eq(committeeTeam.id), committee.deletedAt.isNull)

    override fun findTeamResponses(): List<CommitteeTeamResponse> = responseQuery()
        .where(committeeTeam.deletedAt.isNull)
        .orderBy(committeeTeam.createdAt.desc(), committeeTeam.id.desc(), leaderFirst, committee.name.asc(), committee.id.asc())
        .transform(GroupBy.groupBy(committeeTeam.id).list(teamProjection))

    override fun findTeamResponse(id: UUID): CommitteeTeamResponse? = responseQuery()
        .where(committeeTeam.id.eq(id), committeeTeam.deletedAt.isNull)
        .orderBy(leaderFirst, committee.name.asc(), committee.id.asc())
        .transform(GroupBy.groupBy(committeeTeam.id).`as`(teamProjection))[id]

    override fun findMemberResponses(teamId: UUID): List<CommitteeMemberResponse>? = responseQuery()
        .where(committeeTeam.id.eq(teamId), committeeTeam.deletedAt.isNull)
        .orderBy(leaderFirst, committee.name.asc(), committee.id.asc())
        .transform(GroupBy.groupBy(committeeTeam.id).`as`(GroupBy.list(memberProjection.skipNulls())))[teamId]

    override fun findMemberResponses(teamIds: Collection<UUID>): List<CommitteeMemberResponse> =
        if (teamIds.isEmpty()) emptyList() else query.select(memberProjection).from(committee)
            .where(committee.committeeTeam.id.`in`(teamIds), committee.deletedAt.isNull)
            .orderBy(leaderFirst, committee.name.asc(), committee.id.asc()).fetch()

    override fun findActiveTeam(id: UUID): CommitteeTeam? = query.selectFrom(committeeTeam)
        .where(committeeTeam.id.eq(id), committeeTeam.deletedAt.isNull).fetchOne()
    override fun findActiveForUpdate(id: UUID): CommitteeTeam? = query.selectFrom(committeeTeam)
        .where(committeeTeam.id.eq(id), committeeTeam.deletedAt.isNull)
        .setLockMode(LockModeType.PESSIMISTIC_WRITE).fetchOne()
    override fun existsActiveTeam(name: String, excludingId: UUID?): Boolean = query.selectOne().from(committeeTeam)
        .where(committeeTeam.name.eq(name), committeeTeam.deletedAt.isNull,
            excludingId?.let(committeeTeam.id::ne)).fetchFirst() != null
    override fun existsActiveTeam(id: UUID): Boolean = query.selectOne().from(committeeTeam)
        .where(committeeTeam.id.eq(id), committeeTeam.deletedAt.isNull).fetchFirst() != null
    override fun findActiveMembers(teamIds: Collection<UUID>): List<Committee> =
        if (teamIds.isEmpty()) emptyList() else query.selectFrom(committee)
            .where(committee.committeeTeam.id.`in`(teamIds), committee.deletedAt.isNull)
            .orderBy(leaderFirst, committee.name.asc(), committee.id.asc()).fetch()
    override fun findActiveMember(teamId: UUID, memberId: UUID): Committee? = query.selectFrom(committee)
        .where(committee.id.eq(memberId), committee.committeeTeam.id.eq(teamId), committee.deletedAt.isNull).fetchOne()

    override fun saveAndFlush(team: CommitteeTeam) = teams.saveAndFlush(team)
    override fun saveAndFlush(member: Committee) = members.saveAndFlush(member)
    override fun flush() = teams.flush()
}
