package com.dc2026.exhibition.professor.application.repository

import com.dc2026.exhibition.professor.domain.entity.Professor
import com.dc2026.exhibition.professor.domain.entity.ProfessorContact
import com.dc2026.exhibition.professor.application.dto.ProfessorResult
import com.dc2026.exhibition.professor.application.dto.ProfessorContactResult
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import java.util.UUID

interface ProfessorRepository {
    fun lockOrder()
    fun nextPriority(): Long
    fun countBeforePriority(priority: Long): Long
    fun findNeighborForUpdate(priority: Long, before: Boolean): Professor?
    fun findResponses(pageable: Pageable, campus: String?): Page<ProfessorResult>
    fun findResponse(id: UUID): ProfessorResult?
    fun findContactResponses(professorId: UUID): List<ProfessorContactResult>?
    fun findActiveForUpdate(id: UUID): Professor?
    fun findContacts(professorIds: Collection<UUID>): List<ProfessorContact>
    fun findContact(professorId: UUID, contactId: UUID): ProfessorContact?
    fun saveAndFlush(professor: Professor): Professor
    fun saveAndFlush(contact: ProfessorContact): ProfessorContact
    fun flush()
}
