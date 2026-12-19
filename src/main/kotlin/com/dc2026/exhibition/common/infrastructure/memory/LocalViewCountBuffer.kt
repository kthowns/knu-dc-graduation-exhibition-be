package com.dc2026.exhibition.common.infrastructure.memory

import com.dc2026.exhibition.common.port.ViewCountBuffer
import com.dc2026.exhibition.common.port.ViewTarget
import org.springframework.stereotype.Component
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * 로컬 인메모리 ConcurrentHashMap에 조회수 증가분을 버퍼링한다.
 */
@Component
class LocalViewCountBuffer : ViewCountBuffer {
    private val buffers: Map<ViewTarget, ConcurrentHashMap<UUID, AtomicLong>> = mapOf(
        ViewTarget.PROJECT to ConcurrentHashMap(),
        ViewTarget.DESIGNER to ConcurrentHashMap()
    )

    override fun increment(target: ViewTarget, id: UUID) {
        map(target).computeIfAbsent(id) { AtomicLong(0L) }.incrementAndGet()
    }

    override fun drain(target: ViewTarget): Map<UUID, Long> {
        val local = map(target)
        val drained = LinkedHashMap<UUID, Long>()
        for ((id, counter) in local) {
            val delta = counter.getAndSet(0L)
            if (delta > 0L) {
                drained[id] = delta
            }
            if (counter.get() == 0L) {
                local.remove(id, counter)
            }
        }
        return drained
    }

    override fun restore(target: ViewTarget, counts: Map<UUID, Long>) {
        if (counts.isEmpty()) return
        val local = map(target)
        for ((id, delta) in counts) {
            if (delta > 0L) {
                local.computeIfAbsent(id) { AtomicLong(0L) }.addAndGet(delta)
            }
        }
    }

    private fun map(target: ViewTarget): ConcurrentHashMap<UUID, AtomicLong> =
        requireNotNull(buffers[target])
}
