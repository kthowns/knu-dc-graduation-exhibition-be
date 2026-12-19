package com.dc2026.exhibition.common.config

import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.task.SyncTaskExecutor
import org.springframework.core.task.TaskExecutor
import org.springframework.scheduling.annotation.EnableAsync
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor
import java.util.concurrent.RejectedExecutionHandler

@Configuration
@EnableAsync
class AsyncConfig {
    private val logger = LoggerFactory.getLogger(javaClass)

    @Bean("viewCountExecutor")
    fun viewCountExecutor(
        @Value("\${app.view-count.async-enabled:true}") asyncEnabled: Boolean
    ): TaskExecutor {
        if (!asyncEnabled) return SyncTaskExecutor()

        return ThreadPoolTaskExecutor().apply {
            corePoolSize = 2
            maxPoolSize = 4
            queueCapacity = 1000
            setThreadNamePrefix("view-count-")
            setWaitForTasksToCompleteOnShutdown(true)
            setAwaitTerminationSeconds(10)
            setRejectedExecutionHandler(RejectedExecutionHandler { _, _ ->
                logger.warn("조회수 비동기 실행 큐가 가득 차 요청을 폐기합니다.")
            })
            initialize()
        }
    }
}
