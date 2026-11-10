package com.dc2026.exhibition.guestbook

import com.dc2026.exhibition.auth.domain.model.UserRole
import com.dc2026.exhibition.common.model.AuthUser
import com.dc2026.exhibition.guestbook.application.service.GuestbookService
import com.dc2026.exhibition.guestbook.domain.model.GuestbookWritingPeriod
import com.dc2026.exhibition.support.PostgreSqlTestConfiguration
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.context.annotation.Primary
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext
import org.springframework.jdbc.core.JdbcTemplate
import tools.jackson.databind.json.JsonMapper
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.assertFailsWith
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException
import org.springframework.security.core.context.SecurityContextHolder

@SpringBootTest(properties = [
    "app.guestbook.writing.starts-at=2030-01-02T00:00:00+09:00",
    "app.guestbook.writing.ends-at=2030-01-04T00:00:00+09:00"
])
@ActiveProfiles("integration")
@Import(PostgreSqlTestConfiguration::class, GuestbookIntegrationTests.TimeConfiguration::class)
class GuestbookIntegrationTests {
    @Autowired private lateinit var context: WebApplicationContext
    @Autowired private lateinit var jdbc: JdbcTemplate
    @Autowired private lateinit var clock: TestClock
    @Autowired private lateinit var service: GuestbookService
    private val writingPeriod = GuestbookWritingPeriod(
        Instant.parse("2030-01-01T15:00:00Z"),
        Instant.parse("2030-01-03T15:00:00Z")
    )
    private lateinit var mvc: MockMvc
    private val mapper = JsonMapper.builder().build()
    private val actorId = UUID.randomUUID()
    private val admin = UsernamePasswordAuthenticationToken.authenticated(
        AuthUser(actorId, UserRole.ADMIN), null, listOf(SimpleGrantedAuthority("ROLE_ADMIN"))
    )

    @BeforeEach fun setup() {
        com.dc2026.exhibition.support.persistSessionAdmin(context, actorId)
        clock.now = writingPeriod.startsAt
        mvc = MockMvcBuilders.webAppContextSetup(context).apply<DefaultMockMvcBuilder>(springSecurity()).build()
    }

    @Test fun `anonymous creation persists null auditor and admin soft deletion keeps row but hides public entry`() {
        val response = mvc.perform(post("/api/v1/guestbooks").contentType("application/json")
            .content("""{"authorName":"방문자","content":"<script>hello</script>"}"""))
            .andExpect(status().isCreated).andReturn().response
        val id = mapper.readTree(response.contentAsString).get("data").get("id").stringValue()
        assertEquals(1, jdbc.queryForObject("select count(*) from guestbooks where id = ? and created_by is null", Int::class.java, UUID.fromString(id)))
        assertTrue(mvc.perform(get("/api/v1/guestbooks")).andExpect(status().isOk).andReturn().response.contentAsString.contains(id))
        val page = mvc.perform(get("/admin/guestbooks").with(authentication(admin))).andExpect(status().isOk).andReturn().response.contentAsString
        assertTrue(page.contains("&lt;script&gt;hello&lt;/script&gt;"))
        assertTrue(page.contains("$id/delete"))
        mvc.perform(post("/admin/guestbooks/$id/delete").with(authentication(admin)).with(csrf()))
            .andExpect(status().is3xxRedirection)
        val deletedAt = jdbc.queryForObject("select deleted_at from guestbooks where id = ?", java.sql.Timestamp::class.java, UUID.fromString(id))
        assertEquals(actorId.toString(), jdbc.queryForObject("select deleted_by::text from guestbooks where id = ?", String::class.java, UUID.fromString(id)))
        assertTrue(!mvc.perform(get("/api/v1/guestbooks")).andExpect(status().isOk).andReturn().response.contentAsString.contains(id))
        val deletedPage = mvc.perform(get("/admin/guestbooks").with(authentication(admin))).andExpect(status().isOk).andReturn().response.contentAsString
        assertTrue(deletedPage.contains("삭제됨"))
        assertTrue(deletedPage.contains("&lt;script&gt;hello&lt;/script&gt;"))
        assertTrue(!deletedPage.contains("$id/delete"))
        mvc.perform(post("/admin/guestbooks/$id/delete").with(authentication(admin)).with(csrf())).andExpect(status().is3xxRedirection)
        assertEquals(deletedAt, jdbc.queryForObject("select deleted_at from guestbooks where id = ?", java.sql.Timestamp::class.java, UUID.fromString(id)))
        assertEquals(1, jdbc.queryForObject("select count(*) from guestbooks where id = ?", Int::class.java, UUID.fromString(id)))
    }

    @Test fun `writing is allowed only during domain period including start excluding end`() {
        for ((instant, expected) in listOf(
            writingPeriod.startsAt.minusNanos(1) to 403,
            writingPeriod.startsAt to 201,
            writingPeriod.endsAt.minusNanos(1) to 201,
            writingPeriod.endsAt to 403
        )) {
            clock.now = instant
            val response = mvc.perform(post("/api/v1/guestbooks").contentType("application/json")
                .content("""{"authorName":"기간","content":"테스트"}""" )).andReturn().response
            assertEquals(expected, response.status, instant.toString())
        }
    }

    @Test fun `required values limits malformed requests and page parameters are validated`() {
        for ((name, content) in listOf("" to "본문", "   " to "본문", "이름" to "", "이름" to "  ", "가".repeat(11) to "본문", "이름" to "가".repeat(101))) {
            mvc.perform(post("/api/v1/guestbooks").contentType("application/json")
                .content(mapper.writeValueAsString(mapOf("authorName" to name, "content" to content))))
                .andExpect(status().isBadRequest)
        }
        mvc.perform(post("/api/v1/guestbooks").contentType("application/json").content("{}"))
            .andExpect(status().isBadRequest)
        mvc.perform(post("/api/v1/guestbooks").contentType("application/json")
            .content(mapper.writeValueAsString(mapOf("authorName" to "가".repeat(10), "content" to "나".repeat(100)))))
            .andExpect(status().isCreated)
        for ((parameter, value) in listOf("page" to "-1", "size" to "101", "page" to "abc", "sort" to "content,desc")) {
            mvc.perform(get("/api/v1/guestbooks").param(parameter, value)).andExpect(status().isBadRequest)
        }
    }

    @Test fun `only admin with CSRF can delete and public API offers no deletion`() {
        val response = mvc.perform(post("/api/v1/guestbooks").contentType("application/json")
            .content("""{"authorName":"권한","content":"테스트"}""" )).andExpect(status().isCreated).andReturn().response
        val id = mapper.readTree(response.contentAsString).get("data").get("id").stringValue()
        mvc.perform(get("/admin/guestbooks")).andExpect(status().is3xxRedirection)
        mvc.perform(post("/admin/guestbooks/$id/delete").with(csrf())).andExpect(status().is3xxRedirection)
        mvc.perform(post("/admin/guestbooks/$id/delete").with(user("viewer").roles("USER")).with(csrf())).andExpect(status().isForbidden)
        mvc.perform(post("/admin/guestbooks/$id/delete").with(authentication(admin))).andExpect(status().isForbidden)
        assertFailsWith<AuthenticationCredentialsNotFoundException> { service.delete(UUID.fromString(id), actorId) }
        SecurityContextHolder.getContext().authentication = UsernamePasswordAuthenticationToken.authenticated(
            "viewer", null, listOf(SimpleGrantedAuthority("ROLE_USER"))
        )
        try {
            assertFailsWith<AccessDeniedException> { service.delete(UUID.fromString(id), actorId) }
            assertFailsWith<AccessDeniedException> { service.getAdminGuestbooks(0) }
        } finally {
            SecurityContextHolder.clearContext()
        }
        mvc.perform(delete("/api/v1/guestbooks")).andExpect(status().isMethodNotAllowed)
        assertEquals(1, jdbc.queryForObject("select count(*) from guestbooks where id = ? and deleted_at is null", Int::class.java, UUID.fromString(id)))
    }

    @TestConfiguration class TimeConfiguration {
        @Bean @Primary fun testClock() = TestClock()
    }
    class TestClock : Clock() {
        var now: Instant = Instant.EPOCH
        override fun instant() = now
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId): Clock = Clock.fixed(now, zone)
    }
}
