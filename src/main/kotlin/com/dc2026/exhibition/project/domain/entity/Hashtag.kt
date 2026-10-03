package com.dc2026.exhibition.project.domain.entity

import com.dc2026.exhibition.common.persistence.entity.BaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint

@Entity
@Table(
    name = "hashtags",
    uniqueConstraints = [
        UniqueConstraint(
            name = "uk_hashtags_name",
            columnNames = ["name"]
        )]
)
class Hashtag(
    @Column(name = "name", nullable = false, updatable = false)
    var name: String,

    @Column(name = "usage_count", nullable = false)
    var usageCount: Int = 0,
) : BaseEntity() {
}