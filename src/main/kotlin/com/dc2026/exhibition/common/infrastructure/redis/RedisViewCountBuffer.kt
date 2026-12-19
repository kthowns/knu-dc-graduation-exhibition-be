package com.dc2026.exhibition.common.infrastructure.redis

import com.dc2026.exhibition.common.port.ViewCountBuffer
import com.dc2026.exhibition.common.port.ViewTarget
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.data.redis.core.script.RedisScript
import org.springframework.stereotype.Component
import java.util.UUID

/**
 * Redis Hash에 조회수 증가분을 버퍼링한다.
 */
@Component
class RedisViewCountBuffer(
    private val redis: StringRedisTemplate,
    private val drainViewsScript: RedisScript<List<*>>
) : ViewCountBuffer {

    override fun increment(target: ViewTarget, id: UUID) {
        redis.opsForHash<String, String>().increment(redisKey(target), id.toString(), 1L)
    }

    override fun drain(target: ViewTarget): Map<UUID, Long> {
        val raw = redis.execute(drainViewsScript, listOf(redisKey(target))) ?: return emptyMap()
        val drained = LinkedHashMap<UUID, Long>()
        var idx = 0
        while (idx + 1 < raw.size) {
            val field = raw[idx]?.toString()
            val delta = raw[idx + 1]?.toString()?.toLongOrNull() ?: 0L
            idx += 2
            if (field != null && delta > 0L) {
                runCatching { UUID.fromString(field) }.getOrNull()?.let { id ->
                    drained[id] = (drained[id] ?: 0L) + delta
                }
            }
        }
        return drained
    }

    override fun restore(target: ViewTarget, counts: Map<UUID, Long>) {
        if (counts.isEmpty()) return
        for ((id, delta) in counts) {
            if (delta <= 0L) continue
            redis.opsForHash<String, String>().increment(redisKey(target), id.toString(), delta)
        }
    }

    private fun redisKey(target: ViewTarget): String = when (target) {
        ViewTarget.PROJECT -> PROJECT_VIEWS_KEY
        ViewTarget.DESIGNER -> DESIGNER_VIEWS_KEY
    }

    companion object {
        const val PROJECT_VIEWS_KEY = "dc-exhibition:views:project"
        const val DESIGNER_VIEWS_KEY = "dc-exhibition:views:designer"
    }
}
