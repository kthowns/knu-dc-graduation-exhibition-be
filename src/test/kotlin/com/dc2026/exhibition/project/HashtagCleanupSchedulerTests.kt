package com.dc2026.exhibition.project

import com.dc2026.exhibition.common.config.SchedulingConfig
import com.dc2026.exhibition.project.application.service.HashtagCleanupService
import com.dc2026.exhibition.project.infrastructure.scheduling.HashtagCleanupScheduler
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.verifyNoInteractions
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import org.springframework.scheduling.annotation.ScheduledAnnotationBeanPostProcessor
import org.springframework.scheduling.config.CronTask
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HashtagCleanupSchedulerTests {
    private val service = mock(HashtagCleanupService::class.java)
    private val runner = ApplicationContextRunner()
        .withInitializer(ConfigDataApplicationContextInitializer())
        .withBean(HashtagCleanupService::class.java, { service })
        .withUserConfiguration(SchedulingConfig::class.java, HashtagCleanupScheduler::class.java)

    @Test fun `disabled cron does not register a cleanup trigger`() {
        runner.withSystemProperties("HASHTAG_CLEANUP_CRON=-").run { context ->
            assertNull(context.startupFailure)
            assertTrue(context.getBean(ScheduledAnnotationBeanPostProcessor::class.java).scheduledTasks.isEmpty())
            verifyNoInteractions(service)
        }
    }

    @Test fun `environment cron registers a weekly cleanup trigger`() {
        runner.withSystemProperties("HASHTAG_CLEANUP_CRON=0 0 3 * * SUN").run { context ->
            assertNull(context.startupFailure)
            val task = context.getBean(ScheduledAnnotationBeanPostProcessor::class.java).scheduledTasks.single().task as CronTask
            assertEquals("0 0 3 * * SUN", task.expression)
            verifyNoInteractions(service)
        }
    }
}
