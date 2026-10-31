package com.dc2026.exhibition.project.infrastructure.persistence

import com.dc2026.exhibition.project.application.service.DesignerProjectDeletion
import com.dc2026.exhibition.project.application.repository.HashtagUsageRepository
import com.dc2026.exhibition.project.domain.entity.QProjectHashtag.projectHashtag
import jakarta.persistence.EntityManager
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID
import com.dc2026.exhibition.project.domain.entity.QProject.project
import com.querydsl.jpa.impl.JPAQueryFactory
import jakarta.persistence.LockModeType

@Repository
class DesignerProjectDeletionImpl(private val entityManager: EntityManager, private val query: JPAQueryFactory,
                                 private val usage: HashtagUsageRepository) : DesignerProjectDeletion {
    @Transactional(propagation = Propagation.MANDATORY)
    override fun deleteByDesigner(designerId: UUID, deletedBy: UUID) {
        val now = Instant.now()
        // Future project writes must acquire the designer lock before the project lock.
        query.select(project.id).from(project).where(project.designer.id.eq(designerId))
            .orderBy(project.id.asc()).setLockMode(LockModeType.PESSIMISTIC_WRITE).fetch()
        val tagCounts = query.select(projectHashtag.hashtag.id, projectHashtag.id.count()).from(projectHashtag)
            .where(projectHashtag.project.designer.id.eq(designerId), projectHashtag.deletedAt.isNull,
                projectHashtag.project.deletedAt.isNull, projectHashtag.hashtag.deletedAt.isNull)
            .groupBy(projectHashtag.hashtag.id).fetch()
        for (table in listOf("project_files", "project_hashtags")) {
            entityManager.createNativeQuery(
                """
                update $table set deleted_at = :now, deleted_by = :actor,
                    updated_at = :now, updated_by = :actor
                where deleted_at is null and project_id in
                    (select id from projects where designer_id = :designerId)
                """.trimIndent()
            ).setParameter("now", now).setParameter("actor", deletedBy)
                .setParameter("designerId", designerId).executeUpdate()
        }
        entityManager.createNativeQuery(
            """
            update projects set deleted_at = :now, deleted_by = :actor,
                updated_at = :now, updated_by = :actor
            where designer_id = :designerId and deleted_at is null
            """.trimIndent()
        ).setParameter("now", now).setParameter("actor", deletedBy)
            .setParameter("designerId", designerId).executeUpdate()
        usage.adjustCounts(tagCounts.associate {
            requireNotNull(it.get(projectHashtag.hashtag.id)) to -requireNotNull(it.get(projectHashtag.id.count()))
        })
    }
}
