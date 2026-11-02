package com.dc2026.exhibition.backoffice.domain.entity

import com.dc2026.exhibition.common.entity.BaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Table

@Entity
@Table(name = "support_reports")
class SupportReport(
    @Column(name = "content", nullable = false, updatable = false, columnDefinition = "text")
    val content: String
) : BaseEntity() {
    @Column(name = "checked", nullable = false)
    var checked: Boolean = false
        protected set

    fun markChecked() { checked = true }
}
