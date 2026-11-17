package com.dc2026.exhibition.guestbook.application.repository

import com.dc2026.exhibition.guestbook.domain.entity.Guestbook
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import java.util.UUID
import com.dc2026.exhibition.guestbook.application.dto.GuestbookResult
import com.dc2026.exhibition.guestbook.application.dto.AdminGuestbookResult

interface GuestbookRepository {
    fun findActive(pageable: Pageable): Page<GuestbookResult>
    fun findAll(pageable: Pageable): Page<AdminGuestbookResult>
    fun findForUpdate(id: UUID): Guestbook?
    fun save(guestbook: Guestbook): Guestbook
}
