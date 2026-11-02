package com.dc2026.exhibition.backoffice

import com.dc2026.exhibition.auth.domain.model.UserRole
import com.dc2026.exhibition.backoffice.application.account.DesignerAccountService
import com.dc2026.exhibition.backoffice.application.report.SupportReportService
import com.dc2026.exhibition.common.exception.BusinessException
import com.dc2026.exhibition.common.model.AuthUser
import com.dc2026.exhibition.designer.application.service.DesignerService
import com.dc2026.exhibition.designer.domain.model.DesignerMajorType
import com.dc2026.exhibition.designer.presentation.dto.CreateDesignerRequest
import com.dc2026.exhibition.support.PostgreSqlTestConfiguration
import com.dc2026.exhibition.support.persistSessionAdmin
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.test.context.TestSecurityContextHolder
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.*
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.context.WebApplicationContext
import java.time.Instant
import java.util.UUID
import kotlin.test.*

@SpringBootTest
@ActiveProfiles("integration")
@Import(PostgreSqlTestConfiguration::class)
@Transactional
class SupportReportIntegrationTests {
    @Autowired private lateinit var context: WebApplicationContext
    @Autowired private lateinit var jdbc: JdbcTemplate
    @Autowired private lateinit var designers: DesignerService
    @Autowired private lateinit var accounts: DesignerAccountService
    @Autowired private lateinit var service: SupportReportService
    private lateinit var mvc: MockMvc
    private val adminId = UUID.randomUUID()
    private val designerName = "report-${UUID.randomUUID()}"
    private lateinit var designer: UsernamePasswordAuthenticationToken
    private val admin get() = identity(AuthUser(adminId, UserRole.ADMIN))
    private fun identity(user: AuthUser) = UsernamePasswordAuthenticationToken.authenticated(
        user, null, listOf(SimpleGrantedAuthority("ROLE_${user.role.name}")))
    private fun <T> acting(actor: UsernamePasswordAuthenticationToken = admin, action: () -> T): T {
        TestSecurityContextHolder.setAuthentication(actor)
        return try { action() } finally { TestSecurityContextHolder.clearContext() }
    }

    @BeforeEach fun setup() {
        persistSessionAdmin(context, adminId)
        mvc = MockMvcBuilders.webAppContextSetup(context).apply<DefaultMockMvcBuilder>(springSecurity()).build()
        val owner = acting { designers.createDesigner(CreateDesignerRequest("문의-$designerName", "소개", DesignerMajorType.VISUAL, "Reporter")) }
        acting { accounts.create(designerName, owner.id, Instant.now().plusSeconds(86400)) }
        val id = jdbc.queryForObject("select id from users where username = ?", UUID::class.java, designerName)!!
        designer = identity(AuthUser(id, UserRole.DESIGNER, owner.id))
    }
    @AfterEach fun clear() = TestSecurityContextHolder.clearContext()

    private fun submit(actor: UsernamePasswordAuthenticationToken, text: String) {
        mvc.perform(post("/admin/reports").with(authentication(actor)).with(csrf()).param("content", text))
            .andExpect(status().isCreated).andExpect(jsonPath("$.message").value("리포트를 제출했습니다. 알려주셔서 감사합니다."))
    }
    private fun idFor(content: String): UUID = jdbc.queryForObject(
        "select id from support_reports where content = ?", UUID::class.java, content)!!
    private fun unread(): Long = jdbc.queryForObject(
        "select count(*) from support_reports where checked = false and deleted_at is null", Long::class.java)!!

    @Test fun `both roles see an accessible modal and submit text with authenticated auditing`() {
        for (actor in listOf(admin, designer)) {
            val page = mvc.perform(get("/admin").with(authentication(actor))).andExpect(status().isOk)
                .andReturn().response.contentAsString
            assertTrue(page.contains("id=\"support-report-open\""))
            assertTrue(page.contains("<dialog"))
            assertTrue(page.contains("aria-labelledby=\"support-report-title\""))
            assertTrue(page.contains("/admin/assets/support-report.js"))
            val text = "작성자 검증-${UUID.randomUUID()}"
            mvc.perform(post("/admin/reports").with(authentication(actor)).with(csrf())
                .param("content", "  $text  ").param("checked", "true").param("createdBy", UUID.randomUUID().toString()))
                .andExpect(status().isCreated)
            val row = jdbc.queryForMap("select * from support_reports where id = ?", idFor(text))
            assertEquals((actor.principal as AuthUser).id, row["created_by"])
            assertEquals(row["created_by"], row["updated_by"])
            assertNotNull(row["created_at"])
            assertNotNull(row["updated_at"])
            assertNull(row["deleted_at"])
            assertEquals(false, row["checked"])
        }
    }

    @Test fun `submission requires session authentication CSRF and valid text`() {
        val before = jdbc.queryForObject("select count(*) from support_reports", Long::class.java)
        mvc.perform(post("/admin/reports").with(anonymous()).with(csrf()).param("content", "문의"))
            .andExpect(status().is3xxRedirection)
        mvc.perform(post("/admin/reports").with(authentication(designer)).param("content", "문의"))
            .andExpect(status().isForbidden)
        for (invalid in listOf("", "  \n\t", "가".repeat(5001))) {
            mvc.perform(post("/admin/reports").with(authentication(designer)).with(csrf()).param("content", invalid))
                .andExpect(status().isBadRequest)
        }
        assertEquals(before, jdbc.queryForObject("select count(*) from support_reports", Long::class.java))
        submit(designer, "가".repeat(5000))
        assertEquals(5000, jdbc.queryForObject("select length(content) from support_reports where created_by = ?", Int::class.java,
            (designer.principal as AuthUser).id))
    }

    @Test fun `ADMIN sees author escaped content and KST time even after author account deletion`() {
        val content = "<script>alert('report')</script>\n리포트-${UUID.randomUUID()}"
        submit(designer, content)
        val id = idFor(content)
        jdbc.update("update support_reports set created_at = '2099-01-01T00:00:00Z' where id = ?", id)
        jdbc.update("update users set deleted_at = now() where id = ?", (designer.principal as AuthUser).id)
        val page = mvc.perform(get("/admin/reports").with(authentication(admin))).andExpect(status().isOk)
            .andReturn().response.contentAsString
        assertTrue(page.contains(designerName))
        assertTrue(page.contains("&lt;script&gt;"))
        assertFalse(page.contains("<script>alert('report')</script>"))
        assertTrue(page.contains("2099-01-01 09:00"))
        assertTrue(page.contains("/$id/check"))
    }

    @Test fun `checking is explicit audited idempotent and updates the ADMIN dashboard notice`() {
        val baseline = unread()
        val content = "확인 테스트-${UUID.randomUUID()}"
        submit(designer, content)
        val id = idFor(content)
        val dashboard = mvc.perform(get("/admin").with(authentication(admin))).andExpect(status().isOk).andReturn()
        assertEquals(baseline + 1, dashboard.modelAndView!!.model["unreadReportCount"])
        assertTrue(dashboard.response.contentAsString.contains("확인하지 않은 문의사항"))
        assertTrue(dashboard.response.contentAsString.contains("id=\"unread-report-dialog\""))
        assertTrue(dashboard.response.contentAsString.contains("/admin/assets/unread-report.js"))
        mvc.perform(get("/admin/reports").with(authentication(admin))).andExpect(status().isOk)
        assertEquals(baseline + 1, unread())
        mvc.perform(post("/admin/reports/$id/check").with(authentication(admin))).andExpect(status().isForbidden)
        repeat(2) {
            mvc.perform(post("/admin/reports/$id/check").with(authentication(admin)).with(csrf()).param("checked", "false"))
                .andExpect(status().is3xxRedirection).andExpect(redirectedUrl("/admin/reports?page=0&checked=false"))
        }
        val row = jdbc.queryForMap("select * from support_reports where id = ?", id)
        assertEquals(true, row["checked"])
        assertEquals(adminId, row["updated_by"])
        assertEquals((designer.principal as AuthUser).id, row["created_by"])
        assertEquals(baseline, unread())
        val after = mvc.perform(get("/admin").with(authentication(admin))).andExpect(status().isOk).andReturn()
        assertEquals(baseline, after.modelAndView!!.model["unreadReportCount"])
        if (baseline == 0L) assertFalse(after.response.contentAsString.contains("id=\"unread-report-dialog\""))
    }

    @Test fun `DESIGNER cannot list or check reports and receives no unread report information`() {
        val content = "권한 테스트-${UUID.randomUUID()}"
        submit(admin, content)
        val id = idFor(content)
        mvc.perform(get("/admin/reports").with(authentication(designer))).andExpect(status().isForbidden)
        mvc.perform(post("/admin/reports/$id/check").with(authentication(designer)).with(csrf())).andExpect(status().isForbidden)
        val page = mvc.perform(get("/admin").with(authentication(designer))).andExpect(status().isOk).andReturn()
        assertFalse(page.response.contentAsString.contains("확인하지 않은 문의사항"))
        assertFalse(page.response.contentAsString.contains("id=\"unread-report-dialog\""))
        assertFalse(page.response.contentAsString.contains("href=\"/admin/reports"))
        assertEquals(0L, page.modelAndView!!.model["unreadReportCount"])
        acting(designer) {
            assertFailsWith<AccessDeniedException> { service.list(0, null) }
            assertFailsWith<AccessDeniedException> { service.markChecked(id) }
        }
        mvc.perform(get("/admin/reports").with(anonymous())).andExpect(status().is3xxRedirection)
    }

    @Test fun `list filters and pages reports and rejects missing checks and invalid pages`() {
        val prefix = UUID.randomUUID().toString()
        acting { repeat(21) { service.submit("$prefix-$it") } }
        val first = acting { service.list(0, false) }
        assertEquals(20, first.content.size)
        assertTrue(first.hasNext)
        assertTrue(first.totalElements!! >= 21)
        val second = acting { service.list(1, false) }
        assertTrue(first.content.map { it.id }.intersect(second.content.map { it.id }.toSet()).isEmpty())
        val checked = first.content.first().id
        acting { service.markChecked(checked) }
        assertTrue(acting { service.list(0, true) }.content.any { it.id == checked })
        assertTrue(acting { service.list(0, false) }.content.none { it.id == checked })
        mvc.perform(get("/admin/reports").param("checked", "false").with(authentication(admin)))
            .andExpect(status().isOk)
        mvc.perform(get("/admin/reports").param("page", "-1").with(authentication(admin))).andExpect(status().isBadRequest)
        mvc.perform(post("/admin/reports/${UUID.randomUUID()}/check").with(authentication(admin)).with(csrf()))
            .andExpect(status().isNotFound)
        acting { assertFailsWith<BusinessException> { service.list(-1, null) } }
    }
}
