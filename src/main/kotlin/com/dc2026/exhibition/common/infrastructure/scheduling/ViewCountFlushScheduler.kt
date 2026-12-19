package com.dc2026.exhibition.common.infrastructure.scheduling

import com.dc2026.exhibition.common.application.service.ViewCountFlushService
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component

/**
 * 버퍼에 누적된 조회수를 주기적으로 DB에 반영하는 스케줄러.
 */
@Component
class ViewCountFlushScheduler(
    private val service: ViewCountFlushService
) {
    @Scheduled(fixedDelayString = $$"${app.view-count.flush-delay-ms:60000}")
    fun flush() {
        service.flush()
    }
}
