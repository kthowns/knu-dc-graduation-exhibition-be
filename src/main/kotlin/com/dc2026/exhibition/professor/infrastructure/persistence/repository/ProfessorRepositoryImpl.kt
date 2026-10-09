package com.dc2026.exhibition.professor.infrastructure.persistence.repository

import com.dc2026.exhibition.professor.application.repository.ProfessorRepository
import com.dc2026.exhibition.professor.domain.entity.Professor
import com.dc2026.exhibition.professor.domain.entity.ProfessorContact
import com.dc2026.exhibition.professor.domain.entity.QProfessor.professor
import com.dc2026.exhibition.professor.domain.entity.QProfessorContact.professorContact
import com.dc2026.exhibition.professor.presentation.dto.ProfessorResponse
import com.dc2026.exhibition.professor.presentation.dto.ProfessorContactResponse
import com.querydsl.core.types.Projections
import com.querydsl.jpa.impl.JPAQueryFactory
import jakarta.persistence.LockModeType
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
class ProfessorRepositoryImpl(
    private val query: JPAQueryFactory,
    private val professors: ProfessorJpaRepository,
    private val contacts: ProfessorContactJpaRepository
) : ProfessorRepository {
    private val professorProjection = Projections.constructor(ProfessorResponse::class.java,
        professor.id, professor.name, professor.campus, professor.labAddress, professor.createdAt)
    private val contactProjection = Projections.constructor(ProfessorContactResponse::class.java,
        professorContact.id, professorContact.professor.id, professorContact.type, professorContact.value, professorContact.createdAt)

    override fun findResponses(pageable: Pageable, campus: String?): PageImpl<ProfessorResponse> {
        val predicate = professor.deletedAt.isNull.and(campus?.let(professor.campus::eq))
        val rows = query.select(professorProjection).from(professor).where(predicate)
            .orderBy(professor.createdAt.desc(), professor.id.desc()).offset(pageable.offset).limit(pageable.pageSize.toLong()).fetch()
        val count = query.select(professor.count()).from(professor).where(predicate).fetchOne() ?: 0L
        return PageImpl(withContacts(rows), pageable, count)
    }

    override fun findResponse(id: UUID): ProfessorResponse? {
        val row = query.select(professorProjection).from(professor)
            .where(professor.id.eq(id), professor.deletedAt.isNull).fetchOne() ?: return null
        return withContacts(listOf(row)).single()
    }

    private fun withContacts(rows: List<ProfessorResponse>): List<ProfessorResponse> {
        val contacts = findContactResponses(rows.map { it.id }).groupBy { it.professorId }
        return rows.map { it.copy(contacts = contacts[it.id].orEmpty()) }
    }

    override fun findContactResponses(professorIds: Collection<UUID>): List<ProfessorContactResponse> =
        if (professorIds.isEmpty()) emptyList() else query.select(contactProjection).from(professorContact)
            .where(professorContact.professor.id.`in`(professorIds), professorContact.deletedAt.isNull)
            .orderBy(professorContact.createdAt.desc(), professorContact.id.desc()).fetch()
    override fun existsActive(id: UUID): Boolean = query.selectOne().from(professor)
        .where(professor.id.eq(id), professor.deletedAt.isNull).fetchFirst() != null
    override fun findActiveForUpdate(id: UUID): Professor? = query.selectFrom(professor)
        .where(professor.id.eq(id), professor.deletedAt.isNull).setLockMode(LockModeType.PESSIMISTIC_WRITE).fetchOne()
    override fun findContacts(professorIds: Collection<UUID>): List<ProfessorContact> =
        if (professorIds.isEmpty()) emptyList() else query.selectFrom(professorContact)
            .where(professorContact.professor.id.`in`(professorIds), professorContact.deletedAt.isNull).fetch()
    override fun findContact(professorId: UUID, contactId: UUID): ProfessorContact? = query.selectFrom(professorContact)
        .where(professorContact.id.eq(contactId), professorContact.professor.id.eq(professorId), professorContact.deletedAt.isNull).fetchOne()
    override fun saveAndFlush(professor: Professor) = professors.saveAndFlush(professor)
    override fun saveAndFlush(contact: ProfessorContact) = contacts.saveAndFlush(contact)
    override fun flush() = professors.flush()
}
