package com.dc2026.exhibition.common.config

import com.querydsl.jpa.impl.JPAQueryFactory
import jakarta.persistence.EntityManager
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class QuerydslConfig {
    @Bean
    fun queryFactory(entityManager: EntityManager) = JPAQueryFactory(entityManager)
}
