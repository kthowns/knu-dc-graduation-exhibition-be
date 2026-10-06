package com.dc2026.exhibition.project.infrastructure.persistence

import com.dc2026.exhibition.project.application.service.DesignerProjectDeletion
import jakarta.persistence.EntityManager
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

@Repository
class DesignerProjectDeletionImpl(private val entityManager: EntityManager) : DesignerProjectDeletion {
    @Transactional(propagation = Propagation.MANDATORY)
    override fun deleteByDesigner(designerId: UUID, deletedBy: UUID) {
        val now = Instant.now()
        // Future project writes must acquire the designer lock before the project lock.
        entityManager.createNativeQuery("select id from projects where designer_id = :designerId order by id for update")
            .setParameter("designerId", designerId).resultList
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
    }
}
