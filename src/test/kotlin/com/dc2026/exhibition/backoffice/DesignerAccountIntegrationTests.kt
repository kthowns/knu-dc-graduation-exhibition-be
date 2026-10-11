package com.dc2026.exhibition.backoffice

import com.dc2026.exhibition.auth.domain.model.UserRole
import com.dc2026.exhibition.common.model.AuthUser
import com.dc2026.exhibition.support.PostgreSqlTestConfiguration
import com.dc2026.exhibition.support.persistSessionAdmin
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.test.context.TestSecurityContextHolder
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext
import java.time.Instant
import java.util.UUID
import kotlin.test.*

@SpringBootTest
@ActiveProfiles("integration")
@Import(PostgreSqlTestConfiguration::class)
class DesignerAccountIntegrationTests {
    @Autowired private lateinit var context: WebApplicationContext
    @Autowired private lateinit var jdbc: JdbcTemplate
    private lateinit var mvc: MockMvc
    private val actorId = UUID.randomUUID()
    private fun identity(id: UUID, role: UserRole = UserRole.ADMIN) = UsernamePasswordAuthenticationToken.authenticated(
        AuthUser(id, role), null, listOf(SimpleGrantedAuthority("ROLE_${role.name}")))

    @BeforeEach fun setup() {
        TestSecurityContextHolder.clearContext()
        persistSessionAdmin(context, actorId)
        mvc = MockMvcBuilders.webAppContextSetup(context).apply<DefaultMockMvcBuilder>(springSecurity()).build()
    }
    @AfterEach fun clear() = TestSecurityContextHolder.clearContext()
    private fun account(deleted: Boolean = false): UUID {
        val id = UUID.randomUUID()
        jdbc.update("insert into users (id,username,password,role,expired_at,deleted_at) values (?,?,?,'DESIGNER',?,?)",
            id, "designer-$id", "unused", java.sql.Timestamp.from(Instant.parse("2030-01-01T00:00:00Z")),
            if (deleted) java.sql.Timestamp.from(Instant.now()) else null)
        return id
    }
    private fun expiration(id: UUID): Instant = jdbc.queryForObject(
        "select expired_at from users where id = ?", java.sql.Timestamp::class.java, id)!!.toInstant()

    @Test fun `ADMIN manages DESIGNER expiration in KST and bulk update excludes ADMIN and deleted users`() {
        val first = account()
        val second = account()
        val deleted = account(true)
        val adminBefore = expiration(actorId)
        val page = mvc.perform(get("/admin/users").with(authentication(identity(actorId))))
            .andExpect(status().isOk).andReturn().response.contentAsString
        assertTrue(page.contains("designer-$first"))
        assertFalse(page.contains("designer-$deleted"))
        mvc.perform(post("/admin/users/$first/expiration").with(authentication(identity(actorId))).with(csrf())
            .param("expiredAt", "2031-11-12T00:00:00")).andExpect(status().is3xxRedirection)
        assertEquals(Instant.parse("2031-11-11T15:00:00Z"), expiration(first))
        mvc.perform(post("/admin/users/expiration").with(authentication(identity(actorId))).with(csrf())
            .param("expiredAt", "2032-11-25T00:00:00")).andExpect(status().is3xxRedirection)
        assertEquals(Instant.parse("2032-11-24T15:00:00Z"), expiration(first))
        assertEquals(expiration(first), expiration(second))
        assertEquals(adminBefore, expiration(actorId))
        assertEquals(Instant.parse("2030-01-01T00:00:00Z"), expiration(deleted))
        assertEquals(actorId, jdbc.queryForObject("select updated_by from users where id = ?", UUID::class.java, first))
        val rejected = mvc.perform(post("/admin/users/$actorId/expiration").with(authentication(identity(actorId))).with(csrf())
            .param("expiredAt", "2000-01-01T00:00:00")).andReturn()
        assertNotNull(rejected.flashMap["error"])
        assertEquals(adminBefore, expiration(actorId))
    }

    @Test fun `account management requires ADMIN and CSRF and rejects invalid time`() {
        val id = account()
        mvc.perform(get("/admin/users").with(anonymous())).andExpect(status().is3xxRedirection)
        mvc.perform(get("/admin/users").with(authentication(identity(id, UserRole.DESIGNER))))
            .andExpect(status().isForbidden)
        mvc.perform(post("/admin/users/expiration").with(authentication(identity(actorId))))
            .andExpect(status().isForbidden)
        val invalid = mvc.perform(post("/admin/users/expiration").with(authentication(identity(actorId))).with(csrf())
            .param("expiredAt", "invalid")).andReturn()
        assertNotNull(invalid.flashMap["error"])
        assertEquals(Instant.parse("2030-01-01T00:00:00Z"), expiration(id))
        jdbc.update("update users set expired_at = now() - interval '1 second' where id = ?", id)
        val expired = mvc.perform(get("/admin/users").with(authentication(identity(id, UserRole.DESIGNER))))
            .andExpect(status().is3xxRedirection).andReturn()
        assertTrue(expired.response.redirectedUrl!!.endsWith("?expired"))
    }
}
