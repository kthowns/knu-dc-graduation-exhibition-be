package com.dc2026.exhibition.guestbook.domain.entity

import com.dc2026.exhibition.common.entity.BaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Table
import jakarta.persistence.AttributeOverride
import com.dc2026.exhibition.common.exception.BusinessException
import com.dc2026.exhibition.common.exception.CommonErrorCode

@Entity
@Table(name = "guestbooks")
@AttributeOverride(name = "createdBy", column = Column(name = "created_by", nullable = true, updatable = false))
class Guestbook(
    @Column(name = "author_name", nullable = false)
    val authorName: String,
    @Column(name = "content", nullable = false)
    val content: String,
) : BaseEntity() {
    init {
        if (authorName.isBlank() || authorName.length > 10 || content.isBlank() || content.length > 100)
            throw BusinessException(CommonErrorCode.BAD_REQUEST)
    }
}
