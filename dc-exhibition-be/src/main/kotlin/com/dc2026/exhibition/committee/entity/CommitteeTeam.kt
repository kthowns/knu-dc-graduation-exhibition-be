package com.dc2026.exhibition.committee.entity

import com.dc2026.exhibition.common.persistence.entity.BaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint

@Entity
@Table(
    name = "committee_teams",
    uniqueConstraints = [
        UniqueConstraint(
            name = "uk_committee_teams_name",
            columnNames = ["name"]
        )]
)
class CommitteeTeam(
    @Column(name = "name", nullable = false)
    var name: String,
) : BaseEntity() {
}