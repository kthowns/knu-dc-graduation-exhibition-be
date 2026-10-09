package com.dc2026.exhibition.committee.infrastructure.persistence.repository

import com.dc2026.exhibition.committee.entity.Committee
import com.dc2026.exhibition.committee.entity.CommitteeTeam
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.util.UUID

interface CommitteeTeamJpaRepository : JpaRepository<CommitteeTeam, UUID> {
    fun findAllByDeletedAtIsNullOrderByCreatedAtDescIdDesc(): List<CommitteeTeam>
    fun findByIdAndDeletedAtIsNull(id: UUID): CommitteeTeam?
    fun existsByNameAndDeletedAtIsNull(name: String): Boolean
    fun existsByNameAndDeletedAtIsNullAndIdNot(name: String, id: UUID): Boolean

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from CommitteeTeam t where t.id = :id and t.deletedAt is null")
    fun findActiveForUpdate(@Param("id") id: UUID): CommitteeTeam?
}

interface CommitteeMemberJpaRepository : JpaRepository<Committee, UUID> {
    @Query("""select m from Committee m where m.committeeTeam.id in :teamIds and m.deletedAt is null
        order by case when m.type = com.dc2026.exhibition.committee.domain.model.CommitteeMemberType.LEADER
        then 0 else 1 end, m.createdAt desc, m.id desc""")
    fun findActiveMembers(@Param("teamIds") teamIds: Collection<UUID>): List<Committee>
    fun findByIdAndCommitteeTeamIdAndDeletedAtIsNull(id: UUID, teamId: UUID): Committee?
}
