package com.dc2026.exhibition.backoffice.infrastructure.persistence.repository

import com.dc2026.exhibition.backoffice.application.repository.BackofficeViewCountsRepository
import com.dc2026.exhibition.designer.domain.entity.QDesigner.designer
import com.dc2026.exhibition.project.domain.entity.QProject.project
import com.querydsl.jpa.impl.JPAQueryFactory
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
class BackofficeViewCountsRepositoryImpl(private val query: JPAQueryFactory) : BackofficeViewCountsRepository {
    override fun findDesignerViews(ids: Collection<UUID>): Map<UUID, Long> {
        if (ids.isEmpty()) return emptyMap()
        return query.select(designer.id, designer.views).from(designer)
            .where(designer.id.`in`(ids), designer.deletedAt.isNull).fetch()
            .associate { requireNotNull(it.get(designer.id)) to requireNotNull(it.get(designer.views)) }
    }

    override fun findProjectViews(ids: Collection<UUID>): Map<UUID, Long> {
        if (ids.isEmpty()) return emptyMap()
        return query.select(project.id, project.views).from(project)
            .where(project.id.`in`(ids), project.deletedAt.isNull, project.designer.deletedAt.isNull).fetch()
            .associate { requireNotNull(it.get(project.id)) to requireNotNull(it.get(project.views)) }
    }
}
