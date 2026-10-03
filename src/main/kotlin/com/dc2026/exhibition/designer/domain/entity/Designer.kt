package com.dc2026.exhibition.designer.domain.entity

import com.dc2026.exhibition.common.persistence.entity.BaseEntity
import com.dc2026.exhibition.designer.domain.model.DesignerMajorType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint

@Entity
@Table(
    name = "designers",
    uniqueConstraints = [
        UniqueConstraint(
            name = "uk_designers_name_major_type",
            columnNames = ["name", "major_type"]
        )]
)
class Designer(
    @Column(name = "name", nullable = false)
    var name: String,

    @Column(name = "description", nullable = false)
    var description: String,

    @Column(name = "major_type", nullable = false)
    @Enumerated(EnumType.STRING)
    var majorType: DesignerMajorType
) : BaseEntity() {
    @Column(name = "views", nullable = false)
    var views: Int = 0
}