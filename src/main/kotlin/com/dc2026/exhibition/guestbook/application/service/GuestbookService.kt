package com.dc2026.exhibition.guestbook.application.service

import com.dc2026.exhibition.common.dto.PageResponse
import com.dc2026.exhibition.common.exception.BusinessException
import com.dc2026.exhibition.common.exception.CommonErrorCode
import com.dc2026.exhibition.guestbook.application.repository.GuestbookRepository
import com.dc2026.exhibition.guestbook.domain.model.GuestbookWritingPeriod
import com.dc2026.exhibition.guestbook.domain.entity.Guestbook
import com.dc2026.exhibition.guestbook.presentation.dto.*
import org.springframework.beans.factory.annotation.Value
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.OffsetDateTime
import java.util.UUID

@Service
@Transactional(readOnly = true)
class GuestbookService(
    private val repository: GuestbookRepository,
    private val clock: Clock,
    @Value("\${app.guestbook.writing.starts-at}") startsAt: String,
    @Value("\${app.guestbook.writing.ends-at}") endsAt: String
) {
    private val writingPeriod = GuestbookWritingPeriod(
        OffsetDateTime.parse(startsAt).toInstant(),
        OffsetDateTime.parse(endsAt).toInstant()
    )

    fun getGuestbooks(page: Int, size: Int, sort: String): PageResponse<GuestbookResponse> =
        PageResponse.of(repository.findActive(pageable(page, size, sort)))

    @Transactional
    fun create(request: CreateGuestbookRequest): GuestbookResponse {
        writingPeriod.requireOpen(clock.instant())
        return repository.save(Guestbook(request.authorName, request.content)).response()
    }

    @PreAuthorize("hasRole('ADMIN')")
    fun getAdminGuestbooks(page: Int): PageResponse<AdminGuestbookResponse> =
        PageResponse.of(repository.findAll(pageable(page, 20, "createdAt,desc")))

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    fun delete(id: UUID, actorId: UUID) {
        val guestbook = repository.findForUpdate(id) ?: throw BusinessException(CommonErrorCode.RESOURCE_NOT_FOUND)
        if (guestbook.deletedAt == null) guestbook.delete(actorId)
    }

    private fun pageable(page: Int, size: Int, sort: String): PageRequest {
        if (page < 0 || size !in 1..100 || sort !in setOf("createdAt,desc", "createdAt,asc"))
            throw BusinessException(CommonErrorCode.BAD_REQUEST)
        val direction = if (sort.endsWith("desc")) Sort.Direction.DESC else Sort.Direction.ASC
        return PageRequest.of(page, size, Sort.by(direction, "createdAt", "id"))
    }

    private fun Guestbook.response() = GuestbookResponse(requireNotNull(id), authorName, content, requireNotNull(createdAt))
}
