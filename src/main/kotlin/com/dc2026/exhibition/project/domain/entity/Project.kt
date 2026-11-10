package com.dc2026.exhibition.project.domain.entity

import com.dc2026.exhibition.common.entity.BaseEntity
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


@Entity
@Table(name = "projects")
class Project(
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "designer_id", nullable = false, updatable = false)
    val designer: Designer,

    @Column(name = "title", nullable = false)
    var title: String,

    @Column(name = "type", nullable = false)
    @Enumerated(EnumType.STRING)
    var type: ProjectType,

    @Column(name = "content", nullable = false)
    var content: String,

    ) : BaseEntity() {

    // 조회수는 전용 증감 쿼리로만 갱신
    @Column(name = "views", nullable = false, updatable = false)
    var views: Long = 0

    @Column(name = "thumbnail_url")
    var thumbnailUrl: String? = null

    @Column(name = "booth_image_url")
    var boothImageUrl: String? = null

    @Column(name = "url")
    var url: String? = null
}
