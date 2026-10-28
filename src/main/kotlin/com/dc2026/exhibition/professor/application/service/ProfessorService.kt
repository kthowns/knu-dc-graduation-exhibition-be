package com.dc2026.exhibition.professor.application.service

import com.dc2026.exhibition.common.dto.PageResponse
import com.dc2026.exhibition.common.exception.BusinessException
import com.dc2026.exhibition.common.exception.CommonErrorCode
import com.dc2026.exhibition.professor.application.repository.ProfessorRepository
import com.dc2026.exhibition.professor.domain.entity.ProfessorContact
import com.dc2026.exhibition.professor.presentation.dto.*
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import com.dc2026.exhibition.professor.domain.entity.Professor
import java.util.UUID
import java.net.URI

@Service
@Transactional(readOnly = true)
class ProfessorService(private val repository: ProfessorRepository) {
    fun getProfessors(page: Int, size: Int, campus: String?): PageResponse<ProfessorResponse> {
        if (page < 0 || size !in 1..100 || (campus != null && campus.length > 255)) badRequest()
        return PageResponse.of(repository.findResponses(
            PageRequest.of(page, size, Sort.by("priority").and(Sort.by(Sort.Direction.DESC, "createdAt", "id"))), campus?.takeIf { it.isNotBlank() }
        ))
    }
    fun getProfessor(id: UUID): ProfessorResponse = repository.findResponse(id) ?: notFound()
    fun getContacts(id: UUID): List<ProfessorContactResponse> {
        if (!repository.existsActive(id)) notFound()
        return repository.findContactResponses(listOf(id))
    }

    @Transactional @PreAuthorize("hasRole('ADMIN')")
    fun create(request: CreateProfessorRequest): ProfessorResponse {
        validate(request.name, request.campus, request.labAddress)
        val primaryMajor = request.primaryMajor
        if (primaryMajor.isNullOrBlank() || primaryMajor.length > 64 || (request.secondaryMajor?.length ?: 0) > 64) badRequest()
        val secondaryMajor = request.secondaryMajor?.takeIf { it.isNotBlank() }
        val imageUrl = normalizeImageUrl(request.profileImageUrl)
        repository.lockOrder()
        val professor = repository.saveAndFlush(Professor(request.name, request.campus, request.labAddress, repository.nextPriority(), imageUrl, primaryMajor, secondaryMajor))
        return repository.findResponse(requireNotNull(professor.id)) ?: notFound()
    }

    @Transactional @PreAuthorize("hasRole('ADMIN')")
    fun update(id: UUID, request: UpdateProfessorRequest): ProfessorResponse {
        val professor = activeForUpdate(id)
        validate(request.name, request.campus, request.labAddress)
        val primaryMajor = request.primaryMajor
        if (primaryMajor.isNullOrBlank() || primaryMajor.length > 64 || (request.secondaryMajor?.length ?: 0) > 64) badRequest()
        val secondaryMajor = request.secondaryMajor?.takeIf { it.isNotBlank() }
        val imageUrl = normalizeImageUrl(request.profileImageUrl)
        professor.name = request.name
        professor.campus = request.campus
        professor.labAddress = request.labAddress
        professor.profileImageUrl = imageUrl
        professor.primaryMajor = primaryMajor
        professor.secondaryMajor = secondaryMajor
        repository.flush()
        return repository.findResponse(id) ?: notFound()
    }

    @Transactional @PreAuthorize("hasRole('ADMIN')")
    fun move(id: UUID, direction: String): Int {
        if (direction !in setOf("up", "down")) badRequest()
        repository.lockOrder()
        val professor = activeForUpdate(id)
        val neighbor = repository.findNeighborForUpdate(professor.priority, direction == "up")
            ?: return (repository.countBeforePriority(professor.priority) / 20).toInt()
        val old = professor.priority
        val target = neighbor.priority
        // A positive temporary slot avoids immediate unique-index conflicts during a swap.
        professor.priority = repository.nextPriority()
        repository.flush()
        neighbor.priority = old
        repository.flush()
        professor.priority = target
        repository.flush()
        return (repository.countBeforePriority(professor.priority) / 20).toInt()
    }

    @Transactional @PreAuthorize("hasRole('ADMIN')")
    fun delete(id: UUID, actorId: UUID) {
        val professor = activeForUpdate(id)
        repository.findContacts(listOf(id)).forEach { it.delete(actorId) }
        professor.delete(actorId)
    }

    @Transactional @PreAuthorize("hasRole('ADMIN')")
    fun createContact(id: UUID, request: CreateProfessorContactRequest): ProfessorContactResponse {
        val professor = activeForUpdate(id)
        validate(request.contactValue)
        return repository.saveAndFlush(ProfessorContact(professor, request.contactType, request.contactValue)).response()
    }

    @Transactional @PreAuthorize("hasRole('ADMIN')")
    fun updateContact(id: UUID, contactId: UUID, request: UpdateProfessorContactRequest): ProfessorContactResponse {
        activeForUpdate(id)
        val contact = repository.findContact(id, contactId) ?: notFound()
        validate(request.contactValue)
        contact.type = request.contactType
        contact.value = request.contactValue
        repository.flush()
        return contact.response()
    }

    @Transactional @PreAuthorize("hasRole('ADMIN')")
    fun deleteContact(id: UUID, contactId: UUID, actorId: UUID) {
        activeForUpdate(id)
        val contact = repository.findContact(id, contactId) ?: notFound()
        contact.delete(actorId)
    }

    private fun activeForUpdate(id: UUID) = repository.findActiveForUpdate(id) ?: notFound()
    private fun normalizeImageUrl(value: String?): String? {
        val url = value?.trim()?.takeIf { it.isNotBlank() } ?: return null
        if (url.length > 255) badRequest()
        val uri = try { URI(url) } catch (_: Exception) { badRequest() }
        if (!(url.startsWith("/api/images/") && !url.contains("..")) &&
            !(uri.scheme in setOf("http", "https") && uri.host != null && uri.userInfo == null)) badRequest()
        return url
    }
    private fun validate(vararg values: String) {
        if (values.any { it.isBlank() || it.length > 255 }) badRequest()
    }
    private fun badRequest(): Nothing = throw BusinessException(CommonErrorCode.BAD_REQUEST)
    private fun notFound(): Nothing = throw BusinessException(CommonErrorCode.RESOURCE_NOT_FOUND)
    private fun ProfessorContact.response() = ProfessorContactResponse(
        requireNotNull(id), requireNotNull(professor.id), type, value, requireNotNull(createdAt)
    )
}
