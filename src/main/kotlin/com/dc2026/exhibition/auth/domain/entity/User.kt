package com.dc2026.exhibition.auth.domain.entity

import com.dc2026.exhibition.common.entity.BaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import java.time.Instant

@Entity
@Table(
    name = "users",
    uniqueConstraints = [
        UniqueConstraint(
            "uk_users_username",
            columnNames = ["username"]
        )
    ]
)
class User : BaseEntity() {
    @Column(name = "username", nullable = false, updatable = false)
    var username: String? = null

    @Column(name = "password", nullable = false)
    var password: String? = null

    @Column(name = "expired_at", nullable = false)
    var expiredAt: Instant? = null
}