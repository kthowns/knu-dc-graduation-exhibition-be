package com.dc2026.exhibition.project.infrastructure.persistence.repository

import com.dc2026.exhibition.project.application.repository.HashtagUsageRepository
import com.dc2026.exhibition.project.domain.entity.QProjectHashtag.projectHashtag
import com.querydsl.jpa.impl.JPAQueryFactory
import jakarta.persistence.EntityManager
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Repository
@Transactional(propagation = Propagation.MANDATORY)
class HashtagUsageRepositoryImpl(private val em: EntityManager, private val query: JPAQueryFactory) : HashtagUsageRepository {
    override fun findUsedTagIds(designerId: UUID, ids: Collection<UUID>): Set<UUID> {
        if (ids.isEmpty()) return emptySet()
        em.flush()
        // 디자이너 행 잠금 상태에서 해당 디자이너의 활성 태그 사용 여부 확인
        return query.select(projectHashtag.hashtag.id).distinct().from(projectHashtag)
            .where(projectHashtag.project.designer.id.eq(designerId), projectHashtag.hashtag.id.`in`(ids),
                projectHashtag.deletedAt.isNull, projectHashtag.project.deletedAt.isNull,
                projectHashtag.project.designer.deletedAt.isNull, projectHashtag.hashtag.deletedAt.isNull)
            .fetch().toSet()
    }

    override fun adjustCounts(deltas: Map<UUID, Long>) {
        if (deltas.isEmpty()) return
        em.flush()
        // SQL 산술 연산은 동시에 커밋된 변경을 포함한 현재 행 값을 기준으로 처리
        // 여러 태그의 카운터를 변경할 때는 항상 같은 ID 순서로 갱신
        deltas.toSortedMap().forEach { (id, delta) ->
            if (delta != 0L) {
                em.createNativeQuery("""
                    update hashtags set usage_count = usage_count + :delta
                    where id = :id and deleted_at is null
                """.trimIndent()).setParameter("id", id).setParameter("delta", delta).executeUpdate()
            }
        }
    }
}
