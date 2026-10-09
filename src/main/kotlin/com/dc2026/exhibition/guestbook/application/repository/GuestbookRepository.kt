package com.dc2026.exhibition.guestbook.application.repository

import com.dc2026.exhibition.guestbook.domain.entity.Guestbook
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import java.util.UUID
import com.dc2026.exhibition.guestbook.presentation.dto.GuestbookResponse
import com.dc2026.exhibition.guestbook.presentation.dto.AdminGuestbookResponse

interface GuestbookRepository {
    fun findActive(pageable: Pageable): Page<GuestbookResponse>
    fun findAll(pageable: Pageable): Page<AdminGuestbookResponse>
    fun findForUpdate(id: UUID): Guestbook?
    fun save(guestbook: Guestbook): Guestbook
}
