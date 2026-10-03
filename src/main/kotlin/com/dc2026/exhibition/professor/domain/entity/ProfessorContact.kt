package com.dc2026.exhibition.professor.domain.entity

import com.dc2026.exhibition.common.persistence.entity.BaseEntity
import com.dc2026.exhibition.professor.domain.model.ProfessorContactType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table

@Entity
@Table(name = "professor_contacts")
class ProfessorContact(
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "professor_id", nullable = false)
    var professor: Professor,

    @Column(name = "type", nullable = false)
    @Enumerated(EnumType.STRING)
    var type: ProfessorContactType,

    @Column(name = "value", nullable = false)
    var value: String,
) : BaseEntity() {
}