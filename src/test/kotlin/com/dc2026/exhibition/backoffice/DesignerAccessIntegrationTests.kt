package com.dc2026.exhibition.backoffice

import com.dc2026.exhibition.auth.domain.model.UserRole
import com.dc2026.exhibition.backoffice.application.service.DesignerAccountService
import com.dc2026.exhibition.common.exception.BusinessException
import com.dc2026.exhibition.common.model.AuthUser
import com.dc2026.exhibition.designer.application.service.DesignerService
import com.dc2026.exhibition.designer.domain.model.DesignerMajorType
import com.dc2026.exhibition.designer.application.dto.*
import com.dc2026.exhibition.project.application.service.ProjectService
import com.dc2026.exhibition.project.domain.model.ProjectType
import com.dc2026.exhibition.project.application.dto.*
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
import org.springframework.test.context.bean.override.mockito.MockitoBean
import software.amazon.awssdk.services.s3.S3Client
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
class DesignerAccessIntegrationTests {
    @MockitoBean
    private lateinit var s3Client: S3Client

    @Autowired private lateinit var context: WebApplicationContext
    @Autowired private lateinit var jdbc: JdbcTemplate
    @Autowired private lateinit var designers: DesignerService
    @Autowired private lateinit var projects: ProjectService
    @Autowired private lateinit var accounts: DesignerAccountService
    @Autowired private lateinit var viewCounts: com.dc2026.exhibition.backoffice.application.service.BackofficeViewCountsService
    private lateinit var mvc: MockMvc
    private val adminId = UUID.randomUUID()
    private val admin get() = identity(AuthUser(adminId, UserRole.ADMIN))
    private lateinit var own: DesignerResult
    private lateinit var other: DesignerResult
    private lateinit var designer: UsernamePasswordAuthenticationToken
    private fun identity(user: AuthUser) = UsernamePasswordAuthenticationToken.authenticated(
        user, null, listOf(SimpleGrantedAuthority("ROLE_${user.role.name}")))
    private fun <T> acting(authentication: UsernamePasswordAuthenticationToken = admin, action: () -> T): T {
        TestSecurityContextHolder.setAuthentication(authentication)
        return try { action() } finally { TestSecurityContextHolder.clearContext() }
    }
    @BeforeEach fun setup() {
        TestSecurityContextHolder.clearContext()
        persistSessionAdmin(context, adminId)
        mvc = MockMvcBuilders.webAppContextSetup(context).apply<DefaultMockMvcBuilder>(springSecurity()).build()
        own = acting { designers.createDesigner("own-${UUID.randomUUID()}", "intro", DesignerMajorType.VISUAL, "Own Name") }
        other = acting { designers.createDesigner("other-${UUID.randomUUID()}", "intro", DesignerMajorType.VISUAL, "Other Name") }
        val name = "designer-${UUID.randomUUID()}"
        acting { accounts.create(name, own.id, Instant.now().plusSeconds(86400)) }
        val id = jdbc.queryForObject("select id from users where username = ? and deleted_at is null", UUID::class.java, name)!!
        designer = identity(AuthUser(id, UserRole.DESIGNER, own.id))
    }
    @AfterEach fun clear() = TestSecurityContextHolder.clearContext()

    @Test fun `ADMIN lists show stored views while DESIGNER receives no view counts`() {
        val project = acting { projects.create(own.id, "views-${UUID.randomUUID()}", ProjectType.VISUAL, emptyList(), "body", emptyList(), null, null, null, adminId) }
        jdbc.update("update designers set views = 42 where id = ?", own.id)
        jdbc.update("update projects set views = 17 where id = ?", project.id)
        val earlier = jdbc.queryForObject("""select count(*) from designers where deleted_at is null
            and (created_at,id) < (select created_at,id from designers where id = ?)""", Long::class.java, own.id)!!
        val designerPage = mvc.perform(get("/admin/designers").param("page", (earlier / 20).toString())
            .with(authentication(admin))).andExpect(status().isOk).andReturn().response.contentAsString
        assertTrue(designerPage.contains("<th>조회수</th>"))
        assertTrue(Regex("<tr>.*?/admin/designers/${own.id}.*?<td>42</td>.*?</tr>", RegexOption.DOT_MATCHES_ALL).containsMatchIn(designerPage))
        val adminProject = mvc.perform(get("/admin/projects").param("designerId", own.id.toString())
            .with(authentication(admin))).andExpect(status().isOk).andReturn()
        assertTrue(adminProject.response.contentAsString.contains("<th>조회수</th>"))
        assertTrue(adminProject.response.contentAsString.contains("<td>17</td>"))
        assertEquals(mapOf(project.id to 17L), adminProject.modelAndView!!.model["projectViews"])
        val designerProject = mvc.perform(get("/admin/projects").with(authentication(designer)))
            .andExpect(status().isOk).andReturn()
        assertFalse(designerProject.response.contentAsString.contains("조회수"))
        assertFalse(designerProject.response.contentAsString.contains("<td>17</td>"))
        assertEquals(emptyMap<UUID, Long>(), designerProject.modelAndView!!.model["projectViews"])
        mvc.perform(get("/admin/designers").with(authentication(designer))).andExpect(status().is3xxRedirection)
        acting(designer) {
            assertFailsWith<BusinessException> { viewCounts.findDesignerViews(listOf(own.id)) }
            assertFailsWith<BusinessException> { viewCounts.findProjectViews(listOf(project.id)) }
        }
        assertEquals(42L, jdbc.queryForObject("select views from designers where id = ?", Long::class.java, own.id))
        assertEquals(17L, jdbc.queryForObject("select views from projects where id = ?", Long::class.java, project.id))
        val publicPage = mvc.perform(get("/api/v1/projects").param("designerId", own.id.toString()))
            .andExpect(status().isOk).andReturn().response.contentAsString
        assertFalse(publicPage.contains("\"views\""))
    }

    @Test fun `view columns keep empty list column spans aligned for each role`() {
        val designersPage = mvc.perform(get("/admin/designers").param("page", "99999").with(authentication(admin)))
            .andExpect(status().isOk).andReturn().response.contentAsString
        assertTrue(designersPage.contains("colspan=\"5\""))
        for ((identity, columns) in listOf(admin to 5, designer to 4)) {
            val projectsPage = mvc.perform(get("/admin/projects").param("page", "99999").with(authentication(identity)))
                .andExpect(status().isOk).andReturn().response.contentAsString
            assertTrue(projectsPage.contains("colspan=\"$columns\""))
        }
    }

    @Test fun `Designer sees only own management data and cannot edit name image or delete Designer`() {
        val dashboard = mvc.perform(get("/admin").with(authentication(designer))).andExpect(status().isOk)
            .andReturn().response.contentAsString
        for (path in listOf("users", "professors", "committee-teams", "guestbooks")) {
            assertFalse(dashboard.contains("/admin/$path"))
            mvc.perform(get("/admin/$path").with(authentication(designer))).andExpect(status().isForbidden)
        }
        mvc.perform(get("/admin/designers").with(authentication(designer))).andExpect(status().is3xxRedirection)
        val page = mvc.perform(get("/admin/designers/${own.id}").with(authentication(designer)))
            .andExpect(status().isOk).andReturn().response.contentAsString
        assertTrue(page.contains("readonly"))
        assertFalse(page.contains("/icons"))
        assertFalse(page.contains("/${own.id}/delete"))
        mvc.perform(get("/admin/designers/${other.id}").with(authentication(designer))).andExpect(status().isNotFound)
        mvc.perform(post("/admin/designers/${other.id}/contacts").with(authentication(designer)).with(csrf())
            .param("type", "ETC").param("content", "tampered")).andExpect(status().isForbidden)
        for (path in listOf("/admin/designers/new", "/admin/designers/${own.id}/icons", "/admin/designers/${own.id}/delete")) {
            mvc.perform(post(path).with(authentication(designer)).with(csrf())).andExpect(status().isForbidden)
        }
        val forbiddenName = mvc.perform(post("/admin/designers/${own.id}").with(authentication(designer)).with(csrf())
            .param("name", "changed").param("englishName", "Updated").param("description", "Updated")
            .param("majorType", "INDUSTRIAL")).andExpect(status().isForbidden).andReturn()
        assertEquals(own.name, designers.getDesigner(own.id).name)
        assertTrue(forbiddenName.response.contentAsString.contains("접근 권한"))
        mvc.perform(post("/admin/designers/${own.id}").with(authentication(designer)).with(csrf())
            .param("name", own.name).param("englishName", "Updated").param("description", "Updated")
            .param("majorType", "INDUSTRIAL")).andExpect(status().is3xxRedirection)
        assertEquals("Updated", designers.getDesigner(own.id).englishName)
        mvc.perform(post("/admin/designers/${own.id}/contacts").with(authentication(designer)).with(csrf())
            .param("type", "ETC").param("content", "Own Contact")).andExpect(status().is3xxRedirection)
        val contact = designers.getDesignerContacts(own.id).single()
        mvc.perform(post("/admin/designers/${own.id}/contacts/${contact.id}/delete").with(authentication(designer)).with(csrf()))
            .andExpect(status().is3xxRedirection)
        assertTrue(designers.getDesignerContacts(own.id).isEmpty())
        mvc.perform(get("/api/v1/designers/${other.id}").with(anonymous())).andExpect(status().isOk)
    }

    @Test fun `Designer project CRUD is scoped and forged IDs are rejected by controller and service`() {
        val imageBytes = java.io.ByteArrayOutputStream().also {
            javax.imageio.ImageIO.write(java.awt.image.BufferedImage(2, 2, java.awt.image.BufferedImage.TYPE_INT_RGB), "png", it)
        }.toByteArray()
        val upload = mvc.perform(multipart("/admin/uploads/images")
            .file(org.springframework.mock.web.MockMultipartFile("file", "project.png", "image/png", imageBytes))
            .with(authentication(designer)).with(csrf())).andExpect(status().isCreated).andReturn().response
        val url = tools.jackson.databind.json.JsonMapper.builder().build().readTree(upload.contentAsString).get("url").stringValue()
        try {
            mvc.perform(get(url).with(anonymous())).andExpect(status().isOk)
        } finally { java.nio.file.Files.deleteIfExists(java.nio.file.Path.of("uploads", url.substringAfterLast('/'))) }
        val otherProject = acting { projects.create(other.id, "other-project-${UUID.randomUUID()}", ProjectType.VISUAL, emptyList(), "body", emptyList(), null, null, null, adminId) }
        val created = mvc.perform(post("/admin/projects").with(authentication(designer)).with(csrf())
            .param("title", "own-project-${UUID.randomUUID()}").param("type", "VISUAL").param("content", "body"))
            .andExpect(status().is3xxRedirection).andReturn().response.redirectedUrl!!
        val id = UUID.fromString(created.substringAfterLast('/'))
        assertEquals(own.id, projects.getProject(id).designer.id)
        val page = mvc.perform(get("/admin/projects").with(authentication(designer))).andExpect(status().isOk)
            .andReturn().response.contentAsString
        assertFalse(page.contains(otherProject.title))
        mvc.perform(get("/admin/projects").param("designerId", other.id.toString()).with(authentication(designer)))
            .andExpect(status().isForbidden)
        mvc.perform(get("/admin/projects/${otherProject.id}").with(authentication(designer))).andExpect(status().isNotFound)
        mvc.perform(post("/admin/projects").with(authentication(designer)).with(csrf()).param("designerId", other.id.toString())
            .param("title", "forged").param("type", "VISUAL").param("content", "body")).andExpect(status().isForbidden)
        for (path in listOf("/admin/projects/${otherProject.id}", "/admin/projects/${otherProject.id}/delete")) {
            mvc.perform(post(path).with(authentication(designer)).with(csrf()).param("title", "forged")
                .param("type", "VISUAL").param("content", "body")).andExpect(status().isForbidden)
        }
        acting(designer) {
            assertFailsWith<BusinessException> { projects.delete(otherProject.id, (designer.principal as AuthUser).id) }
            assertFailsWith<BusinessException> { designers.updateDesigner(other.id, other.name, "body", other.majorType, "Updated") }
        }
        mvc.perform(post(created).with(authentication(designer)).with(csrf()).param("title", "updated-${UUID.randomUUID()}")
            .param("type", "DS").param("content", "Updated")).andExpect(status().is3xxRedirection)
        assertEquals(ProjectType.DS, projects.getProject(id).type)
        mvc.perform(post("$created/delete").with(authentication(designer)).with(csrf())).andExpect(status().is3xxRedirection)
        assertFailsWith<BusinessException> { projects.getProject(id) }
        mvc.perform(get("/api/v1/projects/${otherProject.id}").with(anonymous())).andExpect(status().isOk)
    }

    @Test fun `Designer deletion cascades account and revokes access preserving account row`() {
        val principal = designer.principal as AuthUser
        acting { designers.deleteDesigner(own.id, adminId) }
        assertEquals(1, jdbc.queryForObject("select count(*) from users where id = ? and deleted_at is not null and deleted_by = ?",
            Int::class.java, principal.id, adminId))
        mvc.perform(get("/admin").with(authentication(designer))).andExpect(status().is3xxRedirection)
    }
}
