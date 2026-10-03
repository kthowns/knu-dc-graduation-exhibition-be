package com.dc2026.exhibition.project.domain.entity

import com.dc2026.exhibition.common.persistence.entity.BaseEntity
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint

@Entity
@Table(
    name = "project_hashtags",
    uniqueConstraints = [
        UniqueConstraint(
            name = "uk_project_hashtags_project_id_hashtag_id",
            columnNames = ["project_id", "hashtag_id"],
        )]
)
class ProjectHashtag(
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "project_id", nullable = false)
    var project: Project,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "hashtag_id", nullable = false)
    var hashtag: Hashtag,
) : BaseEntity() {
}