package com.dc2026.exhibition.support

import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.testcontainers.service.connection.ServiceConnection
import org.springframework.context.annotation.Bean
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.containers.GenericContainer

@TestConfiguration(proxyBeanMethods = false)
class PostgreSqlTestConfiguration {
    @Bean
    @ServiceConnection(name = "redis")
    fun redis(): GenericContainer<*> = GenericContainer("redis:7.4-alpine").withExposedPorts(6379)

    @Bean
    @ServiceConnection
    fun postgres() = PostgreSQLContainer("postgres:17")
}
