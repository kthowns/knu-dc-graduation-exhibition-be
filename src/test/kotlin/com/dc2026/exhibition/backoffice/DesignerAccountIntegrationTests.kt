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
import org.springframework.security.crypto.password.PasswordEncoder
import com.dc2026.exhibition.backoffice.application.account.DesignerAccountService
import org.springframework.dao.DataIntegrityViolationException
import kotlin.test.*

@SpringBootTest
@ActiveProfiles("integration")
@Import(PostgreSqlTestConfiguration::class)
class DesignerAccountIntegrationTests {
    @Autowired private lateinit var context: WebApplicationContext
    @Autowired private lateinit var jdbc: JdbcTemplate
    @Autowired private lateinit var encoder: PasswordEncoder
    @Autowired private lateinit var accounts: DesignerAccountService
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
            .andExpect(status().is3xxRedirection)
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

    @Test fun `create reset and delete use one time UUID password hashed in DB and permit active identity reuse`() {
        val designerId = UUID.randomUUID()
        jdbc.update("insert into designers (id,name,description,major_type) values (?,?,?,'VISUAL')",
            designerId, "account-$designerId", "intro")
        val name = "account-${UUID.randomUUID()}"
        fun create() = mvc.perform(post("/admin/users").with(authentication(identity(actorId))).with(csrf())
            .param("username", name).param("designerId", designerId.toString()).param("expiredAt", "2030-01-01T00:00:00"))
            .andExpect(status().isOk).andReturn()
        val created = create()
        val password = created.modelAndView!!.model["issuedPassword"] as String
        assertEquals(4, UUID.fromString(password).version())
        assertTrue(created.response.getHeader("Cache-Control")!!.contains("no-store"))
        assertTrue(created.flashMap.isEmpty())
        val id = jdbc.queryForObject("select id from users where username = ? and deleted_at is null", UUID::class.java, name)!!
        fun hash() = jdbc.queryForObject("select password from users where id = ?", String::class.java, id)!!
        assertTrue(encoder.matches(password, hash()))
        assertNotEquals(password, hash())
        assertFailsWith<DataIntegrityViolationException> {
            jdbc.update("insert into users (id,username,password,role,expired_at,designer_id) values (?,?,?,'DESIGNER',now(),?)",
                UUID.randomUUID(), "duplicate-$id", "unused", designerId)
        }
        assertFailsWith<DataIntegrityViolationException> {
            jdbc.update("insert into users (id,username,password,role,expired_at) values (?,?,?,'ADMIN',now())",
                UUID.randomUUID(), name, "unused")
        }
        val list = mvc.perform(get("/admin/users").with(authentication(identity(actorId))))
            .andExpect(status().isOk).andReturn().response.contentAsString
        assertFalse(list.contains(password))
        assertFalse(list.contains(hash()))
        assertNull(create().modelAndView!!.model["issuedPassword"])
        val reset = mvc.perform(post("/admin/users/$id/reset-password").with(authentication(identity(actorId))).with(csrf()))
            .andExpect(status().isOk).andReturn()
        val newPassword = reset.modelAndView!!.model["issuedPassword"] as String
        assertEquals(4, UUID.fromString(newPassword).version())
        assertNotEquals(password, newPassword)
        assertTrue(encoder.matches(newPassword, hash()))
        assertFalse(encoder.matches(password, hash()))
        mvc.perform(post("/admin/users/$id/delete").with(authentication(identity(actorId))).with(csrf()))
            .andExpect(status().is3xxRedirection)
        assertEquals(1, jdbc.queryForObject("select count(*) from users where id = ? and deleted_at is not null", Int::class.java, id))
        assertNotNull(create().modelAndView!!.model["issuedPassword"])
        assertEquals(2, jdbc.queryForObject("select count(*) from users where username = ?", Int::class.java, name))
    }

    @Test fun `concurrent account creation allows only one account for a Designer`() {
        val id = UUID.randomUUID()
        jdbc.update("insert into designers (id,name,description,major_type) values (?,?,?,'VISUAL')", id, "concurrent-$id", "intro")
        val executor = java.util.concurrent.Executors.newFixedThreadPool(2)
        val start = java.util.concurrent.CountDownLatch(1)
        try {
            val futures = (1..2).map { number -> executor.submit<Boolean> {
                TestSecurityContextHolder.setAuthentication(identity(actorId))
                try {
                    start.await()
                    accounts.create("concurrent-$id-$number", id, Instant.now().plusSeconds(86400))
                    true
                } catch (_: com.dc2026.exhibition.common.exception.BusinessException) { false }
                finally { TestSecurityContextHolder.clearContext() }
            } }
            start.countDown()
            assertEquals(1, futures.count { it.get(20, java.util.concurrent.TimeUnit.SECONDS) })
            assertEquals(1, jdbc.queryForObject("select count(*) from users where designer_id = ? and deleted_at is null", Int::class.java, id))
        } finally { executor.shutdownNow() }
    }
}
