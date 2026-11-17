package com.dc2026.exhibition.committee.domain.entity

import com.dc2026.exhibition.common.entity.BaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Table

@Entity
@Table(name = "committee_teams")
class CommitteeTeam(
    @Column(name = "name", nullable = false)
    var name: String,
) : BaseEntity() {
}
