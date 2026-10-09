package com.dc2026.exhibition.committee.infrastructure.persistence.repository

import com.dc2026.exhibition.committee.entity.Committee
import com.dc2026.exhibition.committee.entity.CommitteeTeam
import org.springframework.data.repository.Repository
import java.util.UUID

interface CommitteeTeamJpaRepository : Repository<CommitteeTeam, UUID> {
    fun saveAndFlush(entity: CommitteeTeam): CommitteeTeam
    fun flush()
}
interface CommitteeMemberJpaRepository : Repository<Committee, UUID> {
    fun saveAndFlush(entity: Committee): Committee
}
