package com.dc2026.exhibition.professor.domain.entity

import com.dc2026.exhibition.common.entity.BaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Table
import jakarta.persistence.Enumerated
import jakarta.persistence.EnumType
import com.dc2026.exhibition.professor.domain.model.ProfessorMajorType

@Entity
@Table(name = "professors")
class Professor(
    @Column(name = "name", nullable = false)
    var name: String,

    @Column(name = "campus", nullable = false)
    var campus: String,

    @Column(name = "lab_address", nullable = false)
    var labAddress: String,
    @Column(name = "priority", nullable = false)
    var priority: Long = 1L,
    @Column(name = "profile_image_url")
    var profileImageUrl: String? = null,
    @Enumerated(EnumType.STRING)
    @Column(name = "major_type", length = 16)
    var majorType: ProfessorMajorType? = null,
) : BaseEntity() {
}
