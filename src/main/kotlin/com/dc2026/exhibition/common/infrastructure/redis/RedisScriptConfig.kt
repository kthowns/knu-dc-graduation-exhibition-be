package com.dc2026.exhibition.common.infrastructure.redis

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.io.ClassPathResource
import org.springframework.data.redis.core.script.DefaultRedisScript
import org.springframework.data.redis.core.script.RedisScript

@Configuration
class RedisScriptConfig {
    @Bean
    fun drainViewsScript(): RedisScript<List<*>> = DefaultRedisScript<List<*>>().apply {
        setLocation(ClassPathResource("redis/drain_views.lua"))
        resultType = List::class.java
    }
}
