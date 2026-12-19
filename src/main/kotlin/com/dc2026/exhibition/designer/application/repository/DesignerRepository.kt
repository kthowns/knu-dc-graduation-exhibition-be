package com.dc2026.exhibition.designer.application.repository

import com.dc2026.exhibition.designer.domain.entity.Designer
import com.dc2026.exhibition.designer.domain.entity.DesignerContact
import com.dc2026.exhibition.designer.domain.entity.DesignerIcon
import com.dc2026.exhibition.designer.domain.model.DesignerMajorType
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import java.util.UUID
import com.dc2026.exhibition.designer.application.dto.DesignerResult
import com.dc2026.exhibition.designer.application.dto.DesignerDetailResult
import com.dc2026.exhibition.designer.application.dto.DesignerSummaryResult
import com.dc2026.exhibition.designer.application.dto.DesignerContactResult
import com.dc2026.exhibition.designer.application.dto.DesignerIconResult
import com.dc2026.exhibition.designer.application.dto.DesignerOptionResult

interface DesignerRepository {
    fun findOptions(designerId: UUID? = null): List<DesignerOptionResult>
    fun findSummaries(pageable: Pageable, majorType: DesignerMajorType?, keyword: String? = null): Page<DesignerSummaryResult>
    fun findResponses(pageable: Pageable, majorType: DesignerMajorType?): Page<DesignerResult>
    fun findResponse(id: UUID): DesignerResult?
    fun findDetailResponse(id: UUID, designerId: UUID? = null): DesignerDetailResult?
    fun incrementViews(id: UUID, delta: Long = 1L): Long
    fun findContactResponses(designerId: UUID): List<DesignerContactResult>?
    fun findIconResponses(designerId: UUID): List<DesignerIconResult>?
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
