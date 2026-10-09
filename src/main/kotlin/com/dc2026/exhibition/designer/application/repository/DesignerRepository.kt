package com.dc2026.exhibition.designer.application.repository

import com.dc2026.exhibition.designer.domain.entity.Designer
import com.dc2026.exhibition.designer.domain.entity.DesignerContact
import com.dc2026.exhibition.designer.domain.entity.DesignerIcon
import com.dc2026.exhibition.designer.domain.model.DesignerMajorType
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import java.util.UUID

interface DesignerRepository {
    fun findActive(pageable: Pageable, majorType: DesignerMajorType?): Page<Designer>
    fun findActive(id: UUID): Designer?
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
