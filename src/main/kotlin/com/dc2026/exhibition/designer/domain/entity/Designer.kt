package com.dc2026.exhibition.designer.domain.entity

import com.dc2026.exhibition.common.entity.BaseEntity
import com.dc2026.exhibition.designer.domain.model.DesignerMajorType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Table

@Entity
@Table(name = "designers")
class Designer(
    @Column(name = "name", nullable = false)
    var name: String,

    @Column(name = "description", nullable = false)
    var description: String,

    @Column(name = "major_type", nullable = false)
    @Enumerated(EnumType.STRING)
    var majorType: DesignerMajorType,

    @Column(name = "english_name", nullable = false, length = 64)
    var englishName: String
) : BaseEntity() {
    // 조회수는 전용 증감 쿼리로만 갱신
    @Column(name = "views", nullable = false, updatable = false)
    var views: Long = 0L
}
