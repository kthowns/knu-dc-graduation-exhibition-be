package com.dc2026.exhibition.guestbook.domain.entity

import com.dc2026.exhibition.common.persistence.entity.BaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Table

@Entity
@Table(name = "guestbooks")
class Guestbook(
    @Column(name = "author_name", nullable = false)
    var authorName: String,
    @Column(name = "content", nullable = false)
    var content: String,
) : BaseEntity() {
    init {
        require(authorName.isNotBlank()) { "authorName cannot be blank" }
        require(content.isNotBlank()) { "content cannot be blank" }
    }
}