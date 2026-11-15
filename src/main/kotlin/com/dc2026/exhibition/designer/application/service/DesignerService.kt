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
import java.net.URI
import com.dc2026.exhibition.auth.application.service.BackofficeAccess
import com.dc2026.exhibition.auth.application.service.DesignerAccountDeletion
import org.springframework.security.access.prepost.PreAuthorize

@Service
@Transactional(readOnly = true)
class DesignerService(
    private val repository: DesignerRepository,
    private val projectDeletion: DesignerProjectDeletion,
    private val accountDeletion: DesignerAccountDeletion,
    private val access: BackofficeAccess
) {
    fun getDesignerSummaries(
        page: Int, size: Int, majorType: DesignerMajorType?, keyword: String? = null, sort: String = "name,asc"
    ): PageResponse<DesignerSummaryResponse> {
        if (page < 0 || size !in 1..100) throw BusinessException(CommonErrorCode.BAD_REQUEST)
        val direction = when (sort) {
            "name,asc" -> Sort.Direction.ASC
            "name,desc" -> Sort.Direction.DESC
            else -> throw BusinessException(CommonErrorCode.BAD_REQUEST)
        }
        return PageResponse.of(repository.findSummaries(
            PageRequest.of(page, size, Sort.by(direction, "name").and(Sort.by("id"))), majorType,
            keyword?.trim()?.takeIf { it.isNotEmpty() }
        ))
    }

    fun getDesigners(page: Int, size: Int, majorType: DesignerMajorType?, sort: String = "createdAt,asc"): PageResponse<DesignerResponse> {
        if (page < 0 || size !in 1..100) throw BusinessException(CommonErrorCode.BAD_REQUEST)
        val direction = when (sort) {
            "name,asc" -> Sort.Direction.ASC
            "name,desc" -> Sort.Direction.DESC
            "createdAt,asc" -> Sort.Direction.ASC
            "views,asc" -> Sort.Direction.ASC
            "views,desc" -> Sort.Direction.DESC
            else -> throw BusinessException(CommonErrorCode.BAD_REQUEST)
        }
        val property = when {
            sort.startsWith("views,") -> "views"
            sort.startsWith("name,") -> "name"
            else -> "createdAt"
        }
        return PageResponse.of(repository.findResponses(
            PageRequest.of(page, size, Sort.by(direction, property).and(Sort.by("id"))), majorType
        ))
    }

    @Transactional
    fun getPublicDesigner(designerId: UUID): DesignerDetailResponse {
        if (repository.incrementViews(designerId) == 0L) notFound()
        return getDesigner(designerId)
    }

    fun getDesigner(designerId: UUID): DesignerDetailResponse {
        return repository.findDetailResponse(designerId) ?: notFound()
    }

    fun getBackofficeDesigner(designerId: UUID): DesignerDetailResponse =
        repository.findDetailResponse(designerId, access.queryDesignerId()) ?: notFound()

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    fun createDesigner(request: CreateDesignerRequest): DesignerResponse {
        validateDescription(request.description)
        validateEnglishName(request.englishName)
        checkDuplicate(request.name, request.majorType)
        val designer = persistDesigner { repository.saveAndFlush(Designer(request.name, request.description, request.majorType, request.englishName)) }
        return designer.toResponse()
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN','DESIGNER')")
    fun updateDesigner(designerId: UUID, request: UpdateDesignerRequest): DesignerResponse {
        validateDescription(request.description)
        validateEnglishName(request.englishName)
        val designer = activeDesignerForUpdate(designerId)
        access.requireDesigner(requireNotNull(designer.id))
        if (access.isDesigner() && request.name != designer.name) access.denied()
        checkDuplicate(request.name, request.majorType, designerId)
        designer.name = request.name
        designer.description = request.description
        designer.majorType = request.majorType
        designer.englishName = request.englishName
        persistDesigner { repository.flush() }
        return repository.findResponse(designerId) ?: notFound()
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    fun deleteDesigner(designerId: UUID, actorId: UUID) {
        val designer = activeDesignerForUpdate(designerId)
        repository.findContacts(listOf(designerId)).forEach { it.delete(actorId) }
        repository.findIcons(listOf(designerId)).forEach { it.delete(actorId) }
        projectDeletion.deleteByDesigner(designerId, actorId)
        accountDeletion.deleteByDesigner(designerId, actorId)
        designer.delete(actorId)
    }

    fun getDesignerContacts(designerId: UUID): List<DesignerContactResponse> {
        return repository.findContactResponses(designerId) ?: notFound()
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN','DESIGNER')")
    fun createDesignerContact(designerId: UUID, request: CreateDesignerContactRequest): DesignerContactResponse {
        val designer = activeDesignerForUpdate(designerId)
        access.requireDesigner(requireNotNull(designer.id))
        return repository.saveAndFlush(DesignerContact(designer, request.type, request.content, normalizeContactUrl(request.url))).toResponse()
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN','DESIGNER')")
    fun updateDesignerContact(designerId: UUID, contactId: UUID, request: UpdateDesignerContactRequest): DesignerContactResponse {
        val designer = activeDesignerForUpdate(designerId)
        access.requireDesigner(requireNotNull(designer.id))
        val contact = repository.findContact(designerId, contactId) ?: notFound()
        contact.type = request.type
        contact.content = request.content
        contact.url = normalizeContactUrl(request.url)
        repository.flush()
        return contact.toResponse()
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN','DESIGNER')")
    fun deleteDesignerContact(designerId: UUID, contactId: UUID, actorId: UUID) {
        val designer = activeDesignerForUpdate(designerId)
        access.requireDesigner(requireNotNull(designer.id))
        val contact = repository.findContact(designerId, contactId) ?: notFound()
        contact.delete(actorId)
    }

    fun getDesignerIcons(designerId: UUID): List<DesignerIconResponse> {
        return repository.findIconResponses(designerId) ?: notFound()
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    fun createDesignerIcon(designerId: UUID, request: CreateDesignerIconRequest): DesignerIconResponse {
        val designer = activeDesignerForUpdate(designerId)
        return repository.saveAndFlush(DesignerIcon(designer, request.url, request.type)).toResponse()
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    fun updateDesignerIcon(designerId: UUID, iconId: UUID, request: UpdateDesignerIconRequest): DesignerIconResponse {
        activeDesignerForUpdate(designerId)
        val icon = repository.findIcon(designerId, iconId) ?: notFound()
        icon.url = request.url
        icon.type = request.type
        repository.flush()
        return icon.toResponse()
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    fun deleteDesignerIcon(designerId: UUID, iconId: UUID, actorId: UUID) {
        activeDesignerForUpdate(designerId)
        val icon = repository.findIcon(designerId, iconId) ?: notFound()
        icon.delete(actorId)
    }

    private fun activeDesignerForUpdate(id: UUID): Designer =
        repository.findActiveForUpdate(id) ?: notFound()

    private fun checkDuplicate(name: String, majorType: DesignerMajorType, excludingId: UUID? = null) {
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
        requireNotNull(createdAt), requireNotNull(updatedAt), englishName
    )

    private fun DesignerContact.toResponse() = DesignerContactResponse(
        requireNotNull(id), requireNotNull(designer.id), type, content, requireNotNull(createdAt), url
    )

    private fun validateDescription(value: String) {
        if (value.isBlank() || value.length > 300) throw BusinessException(CommonErrorCode.BAD_REQUEST)
    }

    private fun validateEnglishName(value: String) {
        if (value.isBlank() || value.length > 64) throw BusinessException(CommonErrorCode.BAD_REQUEST)
    }

    private fun normalizeContactUrl(value: String?): String? {
        val url = value?.trim()?.takeIf { it.isNotBlank() } ?: return null
        if (url.length > 255) throw BusinessException(CommonErrorCode.BAD_REQUEST)
        val uri = try { URI(url) } catch (_: Exception) { throw BusinessException(CommonErrorCode.BAD_REQUEST) }
        val valid = when (uri.scheme?.lowercase()) {
            "http", "https" -> uri.host != null && uri.userInfo == null
            "mailto", "tel" -> uri.schemeSpecificPart.isNotBlank() && uri.schemeSpecificPart.none { it.isISOControl() }
            else -> false
        }
        if (!valid) throw BusinessException(CommonErrorCode.BAD_REQUEST)
        return url
    }

    private fun DesignerIcon.toResponse() = DesignerIconResponse(
        requireNotNull(id), requireNotNull(designer.id), url, type, requireNotNull(createdAt)
    )
}
