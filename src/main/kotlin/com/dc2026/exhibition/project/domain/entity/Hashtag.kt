package com.dc2026.exhibition.project.domain.entity

import com.dc2026.exhibition.common.entity.BaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Table


@Entity
@Table(name = "hashtags")
class Hashtag(
    @Column(name = "name", nullable = false, updatable = false)
    var name: String,

    // 활성 태그를 사용하는 고유 디자이너 수
    @Column(name = "usage_count", nullable = false)
    var usageCount: Long = 0L,
) : BaseEntity() {
}
