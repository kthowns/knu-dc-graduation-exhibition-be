package com.dc2026.exhibition.designer.domain.entity

import com.dc2026.exhibition.common.entity.BaseEntity
import com.dc2026.exhibition.designer.domain.model.DesignerContactType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table

@Entity
@Table(name = "designer_contacts")
class DesignerContact(
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "designer_id")
    var designer: Designer,

    @Column(name = "type")
    @Enumerated(EnumType.STRING)
    var type: DesignerContactType,

    @Column(name = "content")
    var content: String,
    @Column(name = "url")
    var url: String? = null
) : BaseEntity() {
}
