package com.dc2026.exhibition.common

import com.dc2026.exhibition.common.application.service.ViewCounter
import com.dc2026.exhibition.common.infrastructure.memory.LocalViewCountBuffer
import com.dc2026.exhibition.common.port.ViewCountBuffer
import com.dc2026.exhibition.common.port.ViewTarget
import org.junit.jupiter.api.Test
import org.mockito.Mockito.*
import org.springframework.data.redis.RedisConnectionFailureException
import java.util.UUID
import kotlin.test.assertEquals

class ViewCounterTests {
    private val redisBuffer = mock(ViewCountBuffer::class.java)
    private val localBuffer = LocalViewCountBuffer()
    private val counter = ViewCounter(redisBuffer, localBuffer)
    private val id = UUID.randomUUID()

    @Test
    fun `uses primary buffer when Redis succeeds`() {
        `when`(redisBuffer.drain(ViewTarget.PROJECT)).thenReturn(mapOf(id to 3L))

        counter.increment(ViewTarget.PROJECT, id)

        verify(redisBuffer).increment(ViewTarget.PROJECT, id)
        assertEquals(mapOf(id to 3L), counter.drain(ViewTarget.PROJECT))
    }

    @Test
    fun `falls back to local buffer on Redis increment and drain failure`() {
        doThrow(RedisConnectionFailureException("down"))
            .`when`(redisBuffer).increment(ViewTarget.DESIGNER, id)
        `when`(redisBuffer.drain(ViewTarget.DESIGNER))
            .thenThrow(RedisConnectionFailureException("down"))

        counter.increment(ViewTarget.DESIGNER, id)
        counter.increment(ViewTarget.DESIGNER, id)

        assertEquals(mapOf(id to 2L), counter.drain(ViewTarget.DESIGNER))
        assertEquals(emptyMap(), counter.drain(ViewTarget.DESIGNER))
    }

    @Test
    fun `merges Redis and local buffer counts on drain`() {
        `when`(redisBuffer.drain(ViewTarget.PROJECT)).thenReturn(mapOf(id to 4L))
        localBuffer.increment(ViewTarget.PROJECT, id)
        localBuffer.increment(ViewTarget.PROJECT, id)

        assertEquals(mapOf(id to 6L), counter.drain(ViewTarget.PROJECT))
        assertEquals(emptyMap(), localBuffer.drain(ViewTarget.PROJECT))
    }

    @Test
    fun `falls back to local buffer when Redis restore fails`() {
        doThrow(RedisConnectionFailureException("down"))
            .`when`(redisBuffer).restore(ViewTarget.PROJECT, mapOf(id to 5L))
        `when`(redisBuffer.drain(ViewTarget.PROJECT))
            .thenThrow(RedisConnectionFailureException("down"))

        counter.restore(ViewTarget.PROJECT, mapOf(id to 5L))

        assertEquals(mapOf(id to 5L), counter.drain(ViewTarget.PROJECT))
    }
}
