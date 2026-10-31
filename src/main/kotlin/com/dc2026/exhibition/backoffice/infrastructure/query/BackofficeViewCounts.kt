package com.dc2026.exhibition.backoffice.infrastructure.query

import com.dc2026.exhibition.auth.application.service.BackofficeAccess
import com.dc2026.exhibition.designer.domain.entity.QDesigner.designer
import com.dc2026.exhibition.project.domain.entity.QProject.project
import com.querydsl.jpa.impl.JPAQueryFactory
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Component
@Transactional(readOnly = true)
class BackofficeViewCounts(private val query: JPAQueryFactory, private val access: BackofficeAccess) {
    fun findDesignerViews(ids: Collection<UUID>): Map<UUID, Long> {
        access.requireAdmin()
        if (ids.isEmpty()) return emptyMap()
        return query.select(designer.id, designer.views).from(designer)
            .where(designer.id.`in`(ids), designer.deletedAt.isNull).fetch()
            .associate { requireNotNull(it.get(designer.id)) to requireNotNull(it.get(designer.views)) }
    }

    fun findProjectViews(ids: Collection<UUID>): Map<UUID, Long> {
        access.requireAdmin()
        if (ids.isEmpty()) return emptyMap()
        return query.select(project.id, project.views).from(project)
            .where(project.id.`in`(ids), project.deletedAt.isNull, project.designer.deletedAt.isNull).fetch()
            .associate { requireNotNull(it.get(project.id)) to requireNotNull(it.get(project.views)) }
    }
}
