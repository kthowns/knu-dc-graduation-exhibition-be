package com.dc2026.exhibition.committee.domain.entity

import com.dc2026.exhibition.common.entity.BaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import com.dc2026.exhibition.committee.domain.model.CommitteeMemberType

@Entity
@Table(name = "committees")
class Committee(
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "committee_team_id", nullable = false)
    var committeeTeam: CommitteeTeam,

    @Column(name = "name", nullable = false)
    var name: String,

    @Column(name = "type", nullable = false)
    @Enumerated(EnumType.STRING)
    var type: CommitteeMemberType
) : BaseEntity() {
}
