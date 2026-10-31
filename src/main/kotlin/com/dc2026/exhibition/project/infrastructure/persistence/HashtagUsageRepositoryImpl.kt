package com.dc2026.exhibition.project.infrastructure.persistence

import com.dc2026.exhibition.project.application.repository.HashtagUsageRepository
import jakarta.persistence.EntityManager
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.UUID

@Repository
@Transactional(propagation = Propagation.MANDATORY)
class HashtagUsageRepositoryImpl(private val em: EntityManager) : HashtagUsageRepository {
    override fun lockNames(names: Collection<String>) {
        // Sort the actual lock keys, so even hash collisions cannot reverse acquisition order.
        // Namespaced transaction locks also cover not-yet-created tags.
        val keys = names.distinct().map { name ->
            val bytes = "dc-exhibition:hashtag-usage:$name".toByteArray(StandardCharsets.UTF_8)
            ByteBuffer.wrap(MessageDigest.getInstance("SHA-256").digest(bytes)).long
        }.distinct().sorted()
        keys.forEach { key ->
            em.createNativeQuery("select 1 from pg_advisory_xact_lock(:lockKey)")
                .setParameter("lockKey", key).singleResult
        }
    }

    override fun refreshCounts(ids: Collection<UUID>) {
        if (ids.isEmpty()) return
        em.flush()
        // A fresh READ COMMITTED statement after acquiring the name locks sees prior committed writers.
        // Recompute from links rather than incrementing an already stale cached value.
        em.createNativeQuery("""
            update hashtags h set usage_count = case when h.deleted_at is null then (
                select count(*) from project_hashtags ph
                join projects p on p.id = ph.project_id
                join designers d on d.id = p.designer_id
                where ph.hashtag_id = h.id and ph.deleted_at is null
                    and p.deleted_at is null and d.deleted_at is null
            ) else 0 end
            where h.id in (:ids)
        """.trimIndent()).setParameter("ids", ids).executeUpdate()
    }
}
