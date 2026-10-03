package com.dc2026.exhibition.auth.domain.entity

import com.dc2026.exhibition.common.persistence.entity.BaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint

@Entity
@Table(
    name = "admin_keys",
    uniqueConstraints = [
        UniqueConstraint(
            "uk_admin_keys_key",
            columnNames = ["key"]
        ),
        UniqueConstraint(
            "uk_admin_keys_name",
            columnNames = ["name"]
        )
    ]
)
class AdminKey : BaseEntity() {
    @Column(name = "name", nullable = false)
    var name: String? = null

    @Column(name = "key", nullable = false)
    var key: String? = null
}