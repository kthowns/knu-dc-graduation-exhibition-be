package com.dc2026.exhibition.guestbook.application.repository

import com.dc2026.exhibition.guestbook.domain.entity.Guestbook
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import java.util.UUID

interface GuestbookRepository {
    fun findActive(pageable: Pageable): Page<Guestbook>
    fun findAll(pageable: Pageable): Page<Guestbook>
    fun findForUpdate(id: UUID): Guestbook?
    fun save(guestbook: Guestbook): Guestbook
}
