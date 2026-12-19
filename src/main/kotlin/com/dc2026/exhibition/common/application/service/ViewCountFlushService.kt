package com.dc2026.exhibition.common.application.service

import com.dc2026.exhibition.common.port.ViewTarget
import org.slf4j.LoggerFactory
import org.springframework.context.event.ContextClosedEvent
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Service

/**
 * 버퍼에 누적된 작품·디자이너 조회수를 주기적으로 DB에 일괄 반영한다.
 */
@Service
class ViewCountFlushService(
    private val viewCounter: ViewCounter,
    private val writer: ViewCountDbWriter
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    fun flush() {
        flushTarget(ViewTarget.PROJECT)
        flushTarget(ViewTarget.DESIGNER)
    }

    @EventListener(ContextClosedEvent::class)
    fun onShutdown() {
        flush()
    }

    private fun flushTarget(target: ViewTarget) {
        val drained = viewCounter.drain(target)
        if (drained.isEmpty()) return

        try {
            writer.apply(target, drained)
        } catch (e: Exception) {
            logger.error("조회수 DB 일괄 반영 실패, 버퍼로 복원합니다. target={}, count={}", target, drained.size, e)
            viewCounter.restore(target, drained)
        }
    }
}
