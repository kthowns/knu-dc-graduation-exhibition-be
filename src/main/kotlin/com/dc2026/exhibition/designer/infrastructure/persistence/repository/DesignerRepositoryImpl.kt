package com.dc2026.exhibition.designer.infrastructure.persistence.repository

import com.dc2026.exhibition.designer.application.repository.DesignerRepository
import com.dc2026.exhibition.designer.domain.entity.Designer
import com.dc2026.exhibition.designer.domain.entity.DesignerContact
import com.dc2026.exhibition.designer.domain.entity.DesignerIcon
import com.dc2026.exhibition.designer.domain.model.DesignerMajorType
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
class DesignerRepositoryImpl(
    private val designers: DesignerJpaRepository,
    private val contacts: DesignerContactJpaRepository,
    private val icons: DesignerIconJpaRepository
) : DesignerRepository {
    override fun findActive(pageable: Pageable, majorType: DesignerMajorType?) =
        if (majorType == null) designers.findAllByDeletedAtIsNull(pageable)
        else designers.findAllByMajorTypeAndDeletedAtIsNull(majorType, pageable)
    override fun findActive(id: UUID) = designers.findByIdAndDeletedAtIsNull(id)
    override fun findActiveForUpdate(id: UUID) = designers.findActiveForUpdate(id)
    override fun exists(name: String, majorType: DesignerMajorType, excludingId: UUID?) =
        if (excludingId == null) designers.existsByNameAndMajorTypeAndDeletedAtIsNull(name, majorType)
        else designers.existsByNameAndMajorTypeAndDeletedAtIsNullAndIdNot(name, majorType, excludingId)
    override fun saveAndFlush(designer: Designer) = designers.saveAndFlush(designer)
    override fun flush() = designers.flush()
    override fun findContacts(designerIds: Collection<UUID>) =
        if (designerIds.isEmpty()) emptyList()
        else contacts.findAllByDesignerIdInAndDeletedAtIsNullOrderByCreatedAtAscIdAsc(designerIds)
    override fun findContact(designerId: UUID, contactId: UUID) =
        contacts.findByIdAndDesignerIdAndDeletedAtIsNull(contactId, designerId)
    override fun saveAndFlush(contact: DesignerContact) = contacts.saveAndFlush(contact)
    override fun findIcons(designerIds: Collection<UUID>) =
        if (designerIds.isEmpty()) emptyList()
        else icons.findAllByDesignerIdInAndDeletedAtIsNullOrderByCreatedAtAscIdAsc(designerIds)
    override fun findIcon(designerId: UUID, iconId: UUID) =
        icons.findByIdAndDesignerIdAndDeletedAtIsNull(iconId, designerId)
    override fun saveAndFlush(icon: DesignerIcon) = icons.saveAndFlush(icon)
}
