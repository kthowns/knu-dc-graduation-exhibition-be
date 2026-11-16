package com.dc2026.exhibition.auth

import com.dc2026.exhibition.support.PostgreSqlTestConfiguration
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.micrometer.metrics.test.autoconfigure.AutoConfigureMetrics
import org.springframework.context.annotation.Import
import org.springframework.test.context.ActiveProfiles
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("integration")
@AutoConfigureMetrics
@Import(PostgreSqlTestConfiguration::class)
class MonitoringSecurityIntegrationTests {
    @Value("\${local.server.port}")
    private var applicationPort: Int = 0

    private val client = HttpClient.newHttpClient()
    private fun get(port: Int, path: String) = client.send(
        HttpRequest.newBuilder(URI("http://localhost:$port$path")).GET().build(),
        HttpResponse.BodyHandlers.ofString()
    )

    @Test fun `metrics are available anonymously on application port`() {
        val metrics = get(applicationPort, "/actuator/prometheus")
        assertEquals(200, metrics.statusCode())
        assertTrue(metrics.body().contains("jvm_memory_used_bytes"))
    }

    @Test fun `other actuator endpoints still require authentication`() {
        assertTrue(get(applicationPort, "/actuator/info").statusCode() in listOf(401, 403))
    }
}
