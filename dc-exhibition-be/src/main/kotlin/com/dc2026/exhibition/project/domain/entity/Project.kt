package com.dc2026.exhibition.project.domain.entity

import com.dc2026.exhibition.common.persistence.entity.BaseEntity
import com.dc2026.exhibition.designer.domain.entity.Designer
import com.dc2026.exhibition.project.domain.model.ProjectType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint

@Entity
@Table(
    name = "projects",
    uniqueConstraints = [
        UniqueConstraint(
            name = "uk_projects_title",
            columnNames = ["title"]
        )]
)
class Project(
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "designer_id", nullable = false)
    var designer: Designer,

    @Column(name = "title", nullable = false)
    var title: String,

    @Column(name = "type", nullable = false)
    @Enumerated(EnumType.STRING)
    var type: ProjectType,

    @Column(name = "content", nullable = false)
    var content: String,

    ) : BaseEntity() {

    @Column(name = "views", nullable = false)
    var views: Int = 0
}