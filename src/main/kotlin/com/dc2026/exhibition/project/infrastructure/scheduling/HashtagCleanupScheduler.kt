package com.dc2026.exhibition.project.infrastructure.scheduling

import com.dc2026.exhibition.project.application.service.HashtagCleanupService
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component

@Component
class HashtagCleanupScheduler(private val service: HashtagCleanupService) {
    private val logger = LoggerFactory.getLogger(javaClass)

    @Scheduled(cron = "\${app.hashtag-cleanup.cron}", zone = "Asia/Seoul")
    fun cleanup() {
        logger.info("미사용 해시태그 정리 완료: {}개 소프트 삭제", service.cleanup())
    }
}
