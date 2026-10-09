package com.dc2026.exhibition.designer.application.service

import com.dc2026.exhibition.common.dto.PageResponse
import com.dc2026.exhibition.common.exception.BusinessException
import com.dc2026.exhibition.common.exception.CommonErrorCode
import com.dc2026.exhibition.designer.application.repository.DesignerRepository
import com.dc2026.exhibition.designer.domain.entity.Designer
import com.dc2026.exhibition.designer.domain.entity.DesignerContact
import com.dc2026.exhibition.designer.domain.entity.DesignerIcon
import com.dc2026.exhibition.designer.domain.exception.DesignerErrorCode
import com.dc2026.exhibition.designer.domain.model.DesignerMajorType
import com.dc2026.exhibition.designer.presentation.dto.*
import com.dc2026.exhibition.project.application.service.DesignerProjectDeletion
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
@Transactional(readOnly = true)
class DesignerService(
    private val repository: DesignerRepository,
    private val projectDeletion: DesignerProjectDeletion
) {
    fun getDesigners(page: Int, size: Int, majorType: DesignerMajorType?): PageResponse<DesignerResponse> {
        if (page < 0 || size !in 1..100) throw BusinessException(CommonErrorCode.BAD_REQUEST)
        val designers = repository.findActive(
            PageRequest.of(page, size, Sort.by("createdAt", "id")), majorType
        )
        val ids = designers.content.map { requireNotNull(it.id) }
        // Batch the children for the page instead of querying per designer.
        val contacts = repository.findContacts(ids).groupBy { it.designer.id }
        val icons = repository.findIcons(ids).groupBy { it.designer.id }
        return PageResponse.of(designers.map { designer ->
            designer.toResponse(contacts[designer.id].orEmpty(), icons[designer.id].orEmpty())
        })
    }

    fun getDesigner(designerId: UUID): DesignerResponse {
        val designer = activeDesigner(designerId)
        return designer.toResponse(
            repository.findContacts(listOf(designerId)), repository.findIcons(listOf(designerId))
        )
    }

    @Transactional
    fun createDesigner(request: CreateDesignerRequest): DesignerResponse {
        checkDuplicate(request.name, request.majorType)
        val designer = persistDesigner { repository.saveAndFlush(Designer(request.name, request.description, request.majorType)) }
        return designer.toResponse()
    }

    @Transactional
    fun updateDesigner(designerId: UUID, request: UpdateDesignerRequest): DesignerResponse {
        val designer = activeDesigner(designerId, lock = true)
        checkDuplicate(request.name, request.majorType, designerId)
        designer.name = request.name
        designer.description = request.description
        designer.majorType = request.majorType
        persistDesigner { repository.flush() }
        return designer.toResponse(repository.findContacts(listOf(designerId)), repository.findIcons(listOf(designerId)))
    }

    @Transactional
    fun deleteDesigner(designerId: UUID, actorId: UUID) {
        val designer = activeDesigner(designerId, lock = true)
        repository.findContacts(listOf(designerId)).forEach { it.delete(actorId) }
        repository.findIcons(listOf(designerId)).forEach { it.delete(actorId) }
        projectDeletion.deleteByDesigner(designerId, actorId)
        designer.delete(actorId)
    }

    fun getDesignerContacts(designerId: UUID): List<DesignerContactResponse> {
        activeDesigner(designerId)
        return repository.findContacts(listOf(designerId)).map { it.toResponse() }
    }

    @Transactional
    fun createDesignerContact(designerId: UUID, request: CreateDesignerContactRequest): DesignerContactResponse {
        val designer = activeDesigner(designerId, lock = true)
        return repository.saveAndFlush(DesignerContact(designer, request.type, request.content)).toResponse()
    }

    @Transactional
    fun updateDesignerContact(designerId: UUID, contactId: UUID, request: UpdateDesignerContactRequest): DesignerContactResponse {
        activeDesigner(designerId, lock = true)
        val contact = repository.findContact(designerId, contactId) ?: notFound()
        contact.type = request.type
        contact.content = request.content
        repository.flush()
        return contact.toResponse()
    }

    @Transactional
    fun deleteDesignerContact(designerId: UUID, contactId: UUID, actorId: UUID) {
        activeDesigner(designerId, lock = true)
        val contact = repository.findContact(designerId, contactId) ?: notFound()
        contact.delete(actorId)
    }

    fun getDesignerIcons(designerId: UUID): List<DesignerIconResponse> {
        activeDesigner(designerId)
        return repository.findIcons(listOf(designerId)).map { it.toResponse() }
    }

    @Transactional
    fun createDesignerIcon(designerId: UUID, request: CreateDesignerIconRequest): DesignerIconResponse {
        val designer = activeDesigner(designerId, lock = true)
        return repository.saveAndFlush(DesignerIcon(designer, request.url, request.type)).toResponse()
    }

    @Transactional
    fun updateDesignerIcon(designerId: UUID, iconId: UUID, request: UpdateDesignerIconRequest): DesignerIconResponse {
        activeDesigner(designerId, lock = true)
        val icon = repository.findIcon(designerId, iconId) ?: notFound()
        icon.url = request.url
        icon.type = request.type
        repository.flush()
        return icon.toResponse()
    }

    @Transactional
    fun deleteDesignerIcon(designerId: UUID, iconId: UUID, actorId: UUID) {
        activeDesigner(designerId, lock = true)
        val icon = repository.findIcon(designerId, iconId) ?: notFound()
        icon.delete(actorId)
    }

    private fun activeDesigner(id: UUID, lock: Boolean = false): Designer =
        (if (lock) repository.findActiveForUpdate(id) else repository.findActive(id)) ?: notFound()

    private fun checkDuplicate(name: String, majorType: DesignerMajorType, excludingId: UUID? = null) {
        // The existing unique constraint includes deleted rows as well.
        if (repository.exists(name, majorType, excludingId)) throw BusinessException(DesignerErrorCode.DUPLICATE_DESIGNER)
    }

    private fun <T> persistDesigner(action: () -> T): T = try {
        action()
    } catch (e: DataIntegrityViolationException) {
        if (generateSequence<Throwable>(e) { it.cause }.any {
                it.message?.contains("uk_designers_name_major_type") == true
            }) throw BusinessException(DesignerErrorCode.DUPLICATE_DESIGNER)
        throw e
    }

    private fun notFound(): Nothing = throw BusinessException(CommonErrorCode.RESOURCE_NOT_FOUND)

    private fun Designer.toResponse(
        contacts: List<DesignerContact> = emptyList(), icons: List<DesignerIcon> = emptyList()
    ) = DesignerResponse(
        requireNotNull(id), name, description, majorType,
        contacts.map { it.toResponse() }, icons.map { it.toResponse() },
        requireNotNull(createdAt), requireNotNull(updatedAt)
    )

    private fun DesignerContact.toResponse() = DesignerContactResponse(
        requireNotNull(id), requireNotNull(designer.id), type, content, requireNotNull(createdAt)
    )

    private fun DesignerIcon.toResponse() = DesignerIconResponse(
        requireNotNull(id), requireNotNull(designer.id), url, type, requireNotNull(createdAt)
    )
}
