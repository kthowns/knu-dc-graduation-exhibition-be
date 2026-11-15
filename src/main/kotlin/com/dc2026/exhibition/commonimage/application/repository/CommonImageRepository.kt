package com.dc2026.exhibition.commonimage.application.repository

import com.dc2026.exhibition.commonimage.domain.entity.CommonImage
import com.dc2026.exhibition.commonimage.domain.model.CommonImageType
import com.dc2026.exhibition.commonimage.presentation.dto.CommonImageResponse
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import java.util.UUID

interface CommonImageRepository {
    fun findResponses(type: CommonImageType, pageable: Pageable): Page<CommonImageResponse>
    fun findResponse(id: UUID): CommonImageResponse?
    fun findActive(id: UUID): CommonImage?
    fun lockTypes(types: Collection<CommonImageType>)
    fun nextPriority(type: CommonImageType): Int
    fun neighbor(image: CommonImage, up: Boolean): CommonImage?
    fun countBefore(image: CommonImage): Long
    fun insert(id: UUID, name: String, url: String, type: CommonImageType, createdBy: UUID)
    fun flush()
}
