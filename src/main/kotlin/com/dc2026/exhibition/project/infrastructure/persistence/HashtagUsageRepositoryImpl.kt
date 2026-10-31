package com.dc2026.exhibition.project.infrastructure.persistence

import com.dc2026.exhibition.project.application.repository.HashtagUsageRepository
import jakarta.persistence.EntityManager
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Repository
@Transactional(propagation = Propagation.MANDATORY)
class HashtagUsageRepositoryImpl(private val em: EntityManager) : HashtagUsageRepository {
    override fun adjustCounts(deltas: Map<UUID, Long>) {
        if (deltas.isEmpty()) return
        em.flush()
        // SQL arithmetic uses the current row value, including concurrent committed updates.
        // Keep a consistent counter-row order when several tags are affected.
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
