package com.dc2026.exhibition.professor.application.repository

import com.dc2026.exhibition.professor.domain.entity.Professor
import com.dc2026.exhibition.professor.domain.entity.ProfessorContact
import com.dc2026.exhibition.professor.presentation.dto.ProfessorResponse
import com.dc2026.exhibition.professor.presentation.dto.ProfessorContactResponse
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import java.util.UUID

interface ProfessorRepository {
    fun lockOrder()
    fun nextPriority(): Long
    fun countBeforePriority(priority: Long): Long
    fun findNeighborForUpdate(priority: Long, before: Boolean): Professor?
    fun findResponses(pageable: Pageable, campus: String?): Page<ProfessorResponse>
    fun findResponse(id: UUID): ProfessorResponse?
    fun findContactResponses(professorIds: Collection<UUID>): List<ProfessorContactResponse>
    fun findContactResponses(professorId: UUID): List<ProfessorContactResponse>?
    fun existsActive(id: UUID): Boolean
    fun findActiveForUpdate(id: UUID): Professor?
    fun findContacts(professorIds: Collection<UUID>): List<ProfessorContact>
    fun findContact(professorId: UUID, contactId: UUID): ProfessorContact?
    fun saveAndFlush(professor: Professor): Professor
    fun saveAndFlush(contact: ProfessorContact): ProfessorContact
    fun flush()
}
