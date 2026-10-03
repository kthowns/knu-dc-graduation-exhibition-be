package com.dc2026.exhibition.committee.entity

import com.dc2026.exhibition.common.persistence.entity.BaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint

@Entity
@Table(
    name = "committees",
    uniqueConstraints = [
        UniqueConstraint(
            name = "uk_committees_committee_team_id_name",
            columnNames = ["committee_team_id", "name"]
        )]
)
class Committee(
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "committee_team_id", nullable = false)
    var committeeTeam: CommitteeTeam,

    @Column(name = "name", nullable = false)
    var name: String
) : BaseEntity() {
}