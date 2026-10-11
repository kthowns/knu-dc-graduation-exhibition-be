package com.dc2026.exhibition.auth.domain.entity

import com.dc2026.exhibition.auth.domain.model.UserRole
import com.dc2026.exhibition.common.entity.BaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import java.time.Instant
import java.util.UUID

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
class User(
    @Column(name = "username", nullable = false, updatable = false)
    var username: String,

    @Column(name = "password", nullable = false)
    var password: String,

    @Column(name = "role", nullable = false)
    @Enumerated(EnumType.STRING)
    var role: UserRole,

    @Column(name = "expired_at", nullable = false)
    var expiredAt: Instant,

    @Column(name = "designer_id")
    var designerId: UUID? = null
) : BaseEntity() {
}
