package com.dc2026.exhibition.common.application.service

import com.dc2026.exhibition.common.event.ViewRecordedEvent
import com.dc2026.exhibition.common.port.ViewCountBuffer
import com.dc2026.exhibition.common.port.ViewTarget
import org.slf4j.LoggerFactory
import org.springframework.context.event.EventListener
import org.springframework.scheduling.annotation.Async
import org.springframework.stereotype.Service
import java.util.UUID

/**
 * 주 버퍼(Redis)에 조회수를 기록하고, 장애 시 warn 로그와 함께 로컬 버퍼로 폴백한다.
 */
@Service
class ViewCounter(
    private val redisViewCountBuffer: ViewCountBuffer,
    private val localViewCountBuffer: ViewCountBuffer
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    @Async("viewCountExecutor")
    @EventListener
    fun onViewRecorded(event: ViewRecordedEvent) {
        increment(event.target, event.id)
    }

    fun increment(target: ViewTarget, id: UUID) {
        try {
            redisViewCountBuffer.increment(target, id)
        } catch (e: Exception) {
            logger.warn("Redis 조회수 증가 실패, 로컬 메모리 버퍼로 폴백합니다. target={}, id={}", target, id, e)
            localViewCountBuffer.increment(target, id)
        }
    }

    fun drain(target: ViewTarget): Map<UUID, Long> {
        val merged = LinkedHashMap<UUID, Long>()
        try {
            merged.putAll(redisViewCountBuffer.drain(target))
        } catch (e: Exception) {
            logger.warn("Redis 조회수 버퍼 비우기 실패, 로컬 메모리 버퍼만 반영합니다. target={}", target, e)
        }

        for ((id, delta) in localViewCountBuffer.drain(target)) {
            if (delta > 0L) {
                merged[id] = (merged[id] ?: 0L) + delta
            }
        }
        return merged
    }

    fun restore(target: ViewTarget, counts: Map<UUID, Long>) {
        if (counts.isEmpty()) return
        try {
            redisViewCountBuffer.restore(target, counts)
        } catch (e: Exception) {
            logger.warn("Redis 조회수 복원 실패, 로컬 메모리 버퍼에 복원합니다. target={}, count={}", target, counts.size, e)
            localViewCountBuffer.restore(target, counts)
        }
    }
}
