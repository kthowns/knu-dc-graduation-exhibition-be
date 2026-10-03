package com.dc2026.exhibition.professor.domain.entity

import com.dc2026.exhibition.common.persistence.entity.BaseEntity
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
) : BaseEntity() {
}