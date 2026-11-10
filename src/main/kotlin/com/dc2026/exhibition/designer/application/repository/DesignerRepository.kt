package com.dc2026.exhibition.designer.application.repository

import com.dc2026.exhibition.designer.domain.entity.Designer
import com.dc2026.exhibition.designer.domain.entity.DesignerContact
import com.dc2026.exhibition.designer.domain.entity.DesignerIcon
import com.dc2026.exhibition.designer.domain.model.DesignerMajorType
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import java.util.UUID
import com.dc2026.exhibition.designer.presentation.dto.DesignerResponse
import com.dc2026.exhibition.designer.presentation.dto.DesignerDetailResponse
import com.dc2026.exhibition.designer.presentation.dto.DesignerSummaryResponse
import com.dc2026.exhibition.designer.presentation.dto.DesignerContactResponse
import com.dc2026.exhibition.designer.presentation.dto.DesignerIconResponse
import com.dc2026.exhibition.designer.presentation.dto.DesignerOptionResponse

interface DesignerRepository {
    fun findOptions(designerId: UUID? = null): List<DesignerOptionResponse>
    fun findSummaries(pageable: Pageable, majorType: DesignerMajorType?, keyword: String? = null): Page<DesignerSummaryResponse>
    fun findResponses(pageable: Pageable, majorType: DesignerMajorType?): Page<DesignerResponse>
    fun findResponse(id: UUID): DesignerResponse?
    fun findDetailResponse(id: UUID, designerId: UUID? = null): DesignerDetailResponse?
    fun incrementViews(id: UUID): Long
    fun findContactResponses(designerId: UUID): List<DesignerContactResponse>?
    fun findIconResponses(designerId: UUID): List<DesignerIconResponse>?
    fun findActiveForUpdate(id: UUID): Designer?
    fun exists(name: String, majorType: DesignerMajorType, excludingId: UUID? = null): Boolean
    fun saveAndFlush(designer: Designer): Designer
    fun flush()
    fun findContacts(designerIds: Collection<UUID>): List<DesignerContact>
    fun findContact(designerId: UUID, contactId: UUID): DesignerContact?
    fun saveAndFlush(contact: DesignerContact): DesignerContact
    fun findIcons(designerIds: Collection<UUID>): List<DesignerIcon>
    fun findIcon(designerId: UUID, iconId: UUID): DesignerIcon?
    fun saveAndFlush(icon: DesignerIcon): DesignerIcon
}
