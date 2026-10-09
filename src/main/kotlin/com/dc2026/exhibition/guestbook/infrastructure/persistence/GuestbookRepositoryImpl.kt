package com.dc2026.exhibition.guestbook.infrastructure.persistence

import com.dc2026.exhibition.guestbook.application.repository.GuestbookRepository
import com.dc2026.exhibition.guestbook.domain.entity.Guestbook
import jakarta.persistence.LockModeType
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.Repository
import org.springframework.stereotype.Component
import java.util.UUID

interface GuestbookJpaRepository : Repository<Guestbook, UUID> {
    fun findByDeletedAtIsNull(pageable: Pageable): Page<Guestbook>
    fun findAll(pageable: Pageable): Page<Guestbook>
    fun saveAndFlush(guestbook: Guestbook): Guestbook

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select g from Guestbook g where g.id = :id")
    fun findForUpdate(id: UUID): Guestbook?
}

@Component
class GuestbookRepositoryImpl(private val repository: GuestbookJpaRepository) : GuestbookRepository {
    override fun findActive(pageable: Pageable) = repository.findByDeletedAtIsNull(pageable)
    override fun findAll(pageable: Pageable) = repository.findAll(pageable)
    override fun findForUpdate(id: UUID) = repository.findForUpdate(id)
    override fun save(guestbook: Guestbook) = repository.saveAndFlush(guestbook)
}
