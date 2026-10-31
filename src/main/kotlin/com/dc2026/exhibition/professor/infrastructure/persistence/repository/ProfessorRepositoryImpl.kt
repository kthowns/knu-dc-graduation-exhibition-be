package com.dc2026.exhibition.professor.infrastructure.persistence.repository

import com.dc2026.exhibition.professor.application.repository.ProfessorRepository
import com.dc2026.exhibition.professor.domain.entity.Professor
import com.dc2026.exhibition.professor.domain.entity.ProfessorContact
import com.dc2026.exhibition.professor.domain.entity.QProfessor.professor
import com.dc2026.exhibition.professor.domain.entity.QProfessorContact.professorContact
import com.dc2026.exhibition.professor.presentation.dto.ProfessorResponse
import com.dc2026.exhibition.professor.presentation.dto.ProfessorContactResponse
import com.querydsl.core.types.Projections
import com.querydsl.core.group.GroupBy
import com.querydsl.jpa.impl.JPAQueryFactory
import jakarta.persistence.LockModeType
import jakarta.persistence.EntityManager
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Repository
import java.util.UUID
import com.dc2026.exhibition.common.exception.BusinessException
import com.dc2026.exhibition.common.exception.CommonErrorCode

@Repository
class ProfessorRepositoryImpl(
    private val query: JPAQueryFactory,
    private val em: EntityManager,
    private val professors: ProfessorJpaRepository,
    private val contacts: ProfessorContactJpaRepository
) : ProfessorRepository {
    private val contactProjection = Projections.constructor(ProfessorContactResponse::class.java,
        professorContact.id, professorContact.professor.id, professorContact.type, professorContact.value, professorContact.createdAt)
    private val professorProjection = Projections.constructor(ProfessorResponse::class.java,
        professor.id, professor.name, professor.campus, professor.labAddress, GroupBy.set(contactProjection.skipNulls()),
        professor.createdAt, professor.priority, professor.profileImageUrl, professor.primaryMajor, professor.secondaryMajor)

    private fun responseQuery() = query.from(professor)
        .leftJoin(professorContact).on(professorContact.professor.id.eq(professor.id), professorContact.deletedAt.isNull)

    override fun findResponses(pageable: Pageable, campus: String?): PageImpl<ProfessorResponse> {
        val predicate = professor.deletedAt.isNull.and(campus?.let(professor.campus::eq))
        val ids = query.select(professor.id).from(professor).where(predicate)
            .orderBy(professor.priority.asc(), professor.createdAt.desc(), professor.id.desc())
            .offset(pageable.offset).limit(pageable.pageSize.toLong()).fetch()
        val count = query.select(professor.count()).from(professor).where(predicate).fetchOne() ?: 0L
        if (ids.isEmpty()) return PageImpl(emptyList(), pageable, count)
        val content = responseQuery().where(professor.id.`in`(ids), professor.deletedAt.isNull)
            .orderBy(professor.priority.asc(), professor.createdAt.desc(), professor.id.desc(),
                professorContact.createdAt.desc(), professorContact.id.desc())
            .transform(GroupBy.groupBy(professor.id).list(professorProjection))
        return PageImpl(content, pageable, count)
    }

    override fun findResponse(id: UUID): ProfessorResponse? = responseQuery()
        .where(professor.id.eq(id), professor.deletedAt.isNull)
        .orderBy(professorContact.createdAt.desc(), professorContact.id.desc())
        .transform(GroupBy.groupBy(professor.id).`as`(professorProjection))[id]

    override fun findContactResponses(professorId: UUID): List<ProfessorContactResponse>? = responseQuery()
        .where(professor.id.eq(professorId), professor.deletedAt.isNull)
        .orderBy(professorContact.createdAt.desc(), professorContact.id.desc())
        .transform(GroupBy.groupBy(professor.id).`as`(GroupBy.list(contactProjection.skipNulls())))[professorId]

    override fun findContactResponses(professorIds: Collection<UUID>): List<ProfessorContactResponse> =
        if (professorIds.isEmpty()) emptyList() else query.select(contactProjection).from(professorContact)
            .where(professorContact.professor.id.`in`(professorIds), professorContact.deletedAt.isNull)
            .orderBy(professorContact.createdAt.desc(), professorContact.id.desc()).fetch()
    override fun existsActive(id: UUID): Boolean = query.selectOne().from(professor)
        .where(professor.id.eq(id), professor.deletedAt.isNull).fetchFirst() != null
    override fun lockOrder() {
        // Transaction-scoped ordering mutex also covers an empty professor table.
        em.createNativeQuery("select 1 from pg_advisory_xact_lock(hashtextextended('professor.priority', 0))").resultList
    }
    override fun nextPriority(): Long {
        val last = query.select(professor.priority.max()).from(professor).where(professor.deletedAt.isNull).fetchOne() ?: 0L
        if (last == Long.MAX_VALUE) throw BusinessException(CommonErrorCode.BAD_REQUEST)
        return last + 1
    }
    override fun findNeighborForUpdate(priority: Long, before: Boolean): Professor? = query.selectFrom(professor)
        .where(professor.deletedAt.isNull, if (before) professor.priority.lt(priority) else professor.priority.gt(priority))
        .orderBy(if (before) professor.priority.desc() else professor.priority.asc())
        .setLockMode(LockModeType.PESSIMISTIC_WRITE).limit(1).fetchOne()
    override fun countBeforePriority(priority: Long): Long = query.select(professor.count()).from(professor)
        .where(professor.deletedAt.isNull, professor.priority.lt(priority)).fetchOne() ?: 0L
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
