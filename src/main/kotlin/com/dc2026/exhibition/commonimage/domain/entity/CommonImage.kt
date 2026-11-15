package com.dc2026.exhibition.commonimage.domain.entity

import com.dc2026.exhibition.common.entity.BaseEntity
import com.dc2026.exhibition.commonimage.domain.model.CommonImageType
import jakarta.persistence.*

@Entity
@Table(name = "common_images")
class CommonImage(
    @Column(nullable = false) var name: String,
    @Column(nullable = false, columnDefinition = "text") var url: String,
    @Enumerated(EnumType.STRING) @Column(nullable = false) var type: CommonImageType,
    @Column(nullable = false) var priority: Int
) : BaseEntity()
