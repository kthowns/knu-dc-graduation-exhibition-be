package com.dc2026.exhibition.common.persistence.entity

import jakarta.persistence.Column
import jakarta.persistence.EntityListeners
import jakarta.persistence.Id
import jakarta.persistence.MappedSuperclass
import org.hibernate.annotations.UuidGenerator
import org.springframework.data.annotation.CreatedBy
import org.springframework.data.annotation.CreatedDate
import org.springframework.data.annotation.LastModifiedBy
import org.springframework.data.annotation.LastModifiedDate
import org.springframework.data.jpa.domain.support.AuditingEntityListener
import java.time.Instant
import java.util.*

@MappedSuperclass
@EntityListeners(AuditingEntityListener::class)
abstract class BaseEntity {
    @Id
    @Column(name = "id", nullable = false, updatable = false)
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    var id: UUID? = null
        protected set

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: Instant? = null
        protected set

    @LastModifiedDate
    @Column(name = "updated_at")
    var updatedAt: Instant? = null
        protected set

    @Column(name = "deleted_at")
    var deletedAt: Instant? = null
        protected set

    @CreatedBy
    @Column(name = "created_by", nullable = false, updatable = false)
    var createdBy: UUID? = null
        protected set

    @LastModifiedBy
    @Column(name = "updated_by")
    var updatedBy: UUID? = null
        protected set

    @Column(name = "deleted_by")
    var deletedBy: UUID? = null
        protected set

    fun delete(deletedBy: UUID) {
        this.deletedAt = Instant.now()
        this.deletedBy = deletedBy
    }

    fun restore() {
        this.deletedAt = null
        this.deletedBy = null
    }
}
