package com.dc2026.exhibition.project.domain.entity

import com.dc2026.exhibition.common.persistence.entity.BaseEntity
import com.dc2026.exhibition.project.domain.model.ProjectFileType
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
    name = "project_files",
    uniqueConstraints = [
        UniqueConstraint(
            name = "uk_project_files_project_id_priority",
            columnNames = ["project_id", "priority"],
        ),
        UniqueConstraint(
            name = "uk_project_files_project_id_url",
            columnNames = ["project_id", "url"],
        )]
)
class ProjectFile(
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "project_id", nullable = false)
    var project: Project,

    @Column(name = "file_type", nullable = false)
    @Enumerated(EnumType.STRING)
    var fileType: ProjectFileType,

    @Column(name = "priority", nullable = false)
    var priority: Int,

    @Column(name = "url", nullable = false)
    var url: String,
) : BaseEntity() {

}