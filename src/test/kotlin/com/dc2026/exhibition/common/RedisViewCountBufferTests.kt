package com.dc2026.exhibition.common

import com.dc2026.exhibition.common.infrastructure.redis.RedisViewCountBuffer
import com.dc2026.exhibition.common.port.ViewTarget
import org.junit.jupiter.api.Test
import org.mockito.Mockito.*
import org.springframework.data.redis.core.HashOperations
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.data.redis.core.script.RedisScript
import java.util.UUID
import kotlin.test.assertEquals

class RedisViewCountBufferTests {
    @Suppress("UNCHECKED_CAST")
    private val hashOps = mock(HashOperations::class.java) as HashOperations<String, String, String>
    private val redis = mock(StringRedisTemplate::class.java).apply {
        `when`(opsForHash<String, String>()).thenReturn(hashOps)
    }
    @Suppress("UNCHECKED_CAST")
    private val drainViewsScript = mock(RedisScript::class.java) as RedisScript<List<*>>
    private val buffer = RedisViewCountBuffer(redis, drainViewsScript)
    private val id = UUID.randomUUID()

    @Test
    fun `increments and drains from Redis`() {
        `when`(hashOps.increment(RedisViewCountBuffer.PROJECT_VIEWS_KEY, id.toString(), 1L)).thenReturn(1L, 2L)
        `when`(redis.execute(any(RedisScript::class.java), eq(listOf(RedisViewCountBuffer.PROJECT_VIEWS_KEY))))
            .thenReturn(listOf(id.toString(), "2"))

        buffer.increment(ViewTarget.PROJECT, id)
        buffer.increment(ViewTarget.PROJECT, id)

        verify(hashOps, times(2)).increment(RedisViewCountBuffer.PROJECT_VIEWS_KEY, id.toString(), 1L)
        assertEquals(mapOf(id to 2L), buffer.drain(ViewTarget.PROJECT))
    }

    @Test
    fun `restores counts back to Redis`() {
        buffer.restore(ViewTarget.DESIGNER, mapOf(id to 5L))

        verify(hashOps).increment(RedisViewCountBuffer.DESIGNER_VIEWS_KEY, id.toString(), 5L)
    }
}
