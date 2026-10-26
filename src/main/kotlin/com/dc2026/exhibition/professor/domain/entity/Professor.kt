package com.dc2026.exhibition.professor.domain.entity

import com.dc2026.exhibition.common.entity.BaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Table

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
    @Column(name = "primary_major", length = 64)
    var primaryMajor: String? = null,
    @Column(name = "secondary_major", length = 64)
    var secondaryMajor: String? = null,
) : BaseEntity() {
}
