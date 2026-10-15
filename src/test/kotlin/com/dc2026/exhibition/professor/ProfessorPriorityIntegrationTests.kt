package com.dc2026.exhibition.professor

import com.dc2026.exhibition.auth.domain.model.UserRole
import com.dc2026.exhibition.common.model.AuthUser
import com.dc2026.exhibition.professor.application.service.ProfessorService
import com.dc2026.exhibition.professor.presentation.dto.CreateProfessorRequest
import com.dc2026.exhibition.professor.domain.model.ProfessorMajorType
import com.dc2026.exhibition.professor.presentation.dto.ProfessorResponse
import com.dc2026.exhibition.professor.presentation.dto.UpdateProfessorRequest
import com.dc2026.exhibition.common.exception.BusinessException
import org.springframework.mock.web.MockMultipartFile
import tools.jackson.databind.json.JsonMapper
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.nio.file.Path
import javax.imageio.ImageIO
import com.dc2026.exhibition.support.PostgreSqlTestConfiguration
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.context.SecurityContextHolder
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
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.*

@SpringBootTest
@ActiveProfiles("integration")
@Import(PostgreSqlTestConfiguration::class)
class ProfessorPriorityIntegrationTests {
    @Autowired private lateinit var service: ProfessorService
    @Autowired private lateinit var jdbc: JdbcTemplate
    @Autowired private lateinit var context: WebApplicationContext
    private lateinit var mvc: MockMvc
    private val actor = UUID.randomUUID()
    private fun admin() = UsernamePasswordAuthenticationToken.authenticated(
        AuthUser(actor, UserRole.ADMIN), null, listOf(SimpleGrantedAuthority("ROLE_ADMIN"))
    )
    @BeforeEach fun setup() {
        com.dc2026.exhibition.support.persistSessionAdmin(context, actor)
        TestSecurityContextHolder.clearContext()
        mvc = MockMvcBuilders.webAppContextSetup(context).apply<DefaultMockMvcBuilder>(springSecurity()).build()
    }
    @AfterEach fun clear() = TestSecurityContextHolder.clearContext()
    private fun <T> asAdmin(action: () -> T): T {
        SecurityContextHolder.getContext().authentication = admin()
        return try { action() } finally { TestSecurityContextHolder.clearContext() }
    }
    private fun create(campus: String) = asAdmin { service.create(CreateProfessorRequest("교수-${UUID.randomUUID()}", campus, "연구실", majorType = ProfessorMajorType.VISUAL)) }

    @Test fun `new professors append automatically and arrows swap without duplicate priorities`() {
        val campus = UUID.randomUUID().toString()
        val first = create(campus)
        val second = create(campus)
        assertTrue(first.priority > 0)
        assertEquals(first.priority + 1, second.priority)
        mvc.perform(post("/admin/professors/${second.id}/move").param("direction", "up")
            .with(authentication(admin())).with(csrf())).andExpect(status().is3xxRedirection)
        assertEquals(listOf(second.id, first.id), service.getProfessors(0, 100, campus).content.map { it.id })
        assertEquals(first.priority, service.getProfessor(second.id).priority)
        assertEquals(second.priority, service.getProfessor(first.id).priority)
        asAdmin { service.move(second.id, "down") }
        assertEquals(listOf(first.id, second.id), service.getProfessors(0, 100, campus).content.map { it.id })
        val added = create(campus)
        assertEquals(second.priority + 1, added.priority)
        val page = mvc.perform(get("/admin/professors").with(authentication(admin())))
            .andExpect(status().isOk).andReturn().response.contentAsString
        assertTrue(page.contains("표시 순서"))
        assertTrue(page.contains("/move"))
        val form = mvc.perform(get("/admin/professors/new").with(authentication(admin())))
            .andExpect(status().isOk).andReturn().response.contentAsString
        assertTrue(form.contains("자동 지정"))
        assertTrue(!form.contains("name=\"priority\""))
        assertEquals(0, jdbc.queryForObject("select count(*) from (select priority from professors where deleted_at is null group by priority having count(*) > 1) duplicates", Int::class.java))
    }

    @Test fun `database rejects zero and active duplicates and move requires ADMIN and CSRF`() {
        val campus = UUID.randomUUID().toString()
        val first = create(campus)
        val second = create(campus)
        assertFailsWith<DataIntegrityViolationException> { jdbc.update("update professors set priority = 0 where id = ?", first.id) }
        assertFailsWith<DataIntegrityViolationException> { jdbc.update("update professors set priority = ? where id = ?", second.priority, first.id) }
        mvc.perform(post("/admin/professors/${first.id}/move").param("direction", "up").with(anonymous()).with(csrf()))
            .andExpect(status().is3xxRedirection)
        mvc.perform(post("/admin/professors/${first.id}/move").param("direction", "up").with(user("viewer").roles("USER")).with(csrf()))
            .andExpect(status().isForbidden)
        mvc.perform(post("/admin/professors/${first.id}/move").param("direction", "up").with(authentication(admin())))
            .andExpect(status().isForbidden)
        mvc.perform(post("/admin/professors/${first.id}/move").param("direction", "invalid").with(authentication(admin())).with(csrf()))
            .andExpect(status().isBadRequest)
        assertEquals(first.priority, service.getProfessor(first.id).priority)
    }

    @Test fun `concurrent registration appends distinct consecutive priorities`() {
        val campus = UUID.randomUUID().toString()
        val ready = CountDownLatch(2)
        val start = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(2)
        try {
            val requests = (1..2).map { pool.submit<ProfessorResponse> {
                ready.countDown()
                check(start.await(10, TimeUnit.SECONDS))
                create(campus)
            } }
            assertTrue(ready.await(10, TimeUnit.SECONDS))
            start.countDown()
            val priorities = requests.map { it.get(20, TimeUnit.SECONDS).priority }.sorted()
            assertTrue(priorities.first() > 0)
            assertEquals(priorities.first() + 1, priorities.last())
        } finally { start.countDown(); pool.shutdownNow() }
    }

    @Test fun `profile upload URL saves previews replaces and clears without changing priority`() {
        val output = ByteArrayOutputStream()
        ImageIO.write(BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", output)
        val uploaded = mvc.perform(multipart("/admin/uploads/images")
            .file(MockMultipartFile("file", "profile.png", "image/png", output.toByteArray()))
            .with(authentication(admin())).with(csrf()))
            .andExpect(status().isCreated).andReturn().response.contentAsString
        val url = JsonMapper.builder().build().readTree(uploaded).get("url").stringValue()
        try {
            val created = mvc.perform(post("/admin/professors").with(authentication(admin())).with(csrf())
                .param("name", "이미지 교수").param("campus", UUID.randomUUID().toString()).param("labAddress", "연구실")
                .param("majorType", "VISUAL").param("profileImageUrl", url)).andExpect(status().is3xxRedirection).andReturn().response.redirectedUrl!!
            val id = UUID.fromString(created.substringAfterLast('/'))
            val professor = service.getProfessor(id)
            assertEquals(url, professor.profileImageUrl)
            val html = mvc.perform(get(created).with(authentication(admin()))).andExpect(status().isOk).andReturn().response.contentAsString
            assertTrue(html.contains(url))
            assertTrue(html.contains("profile-preview"))
            val json = mvc.perform(get("/api/v1/professors/$id")).andExpect(status().isOk).andReturn().response.contentAsString
            assertTrue(json.contains(url))
            asAdmin { service.update(id, UpdateProfessorRequest(professor.name, professor.campus, professor.labAddress, "https://images.example.com/replaced.png", ProfessorMajorType.VISUAL)) }
            assertEquals("https://images.example.com/replaced.png", service.getProfessor(id).profileImageUrl)
            assertFailsWith<BusinessException> {
                asAdmin { service.update(id, UpdateProfessorRequest(professor.name, professor.campus, professor.labAddress, "javascript:alert(1)", ProfessorMajorType.VISUAL)) }
            }
            asAdmin { service.update(id, UpdateProfessorRequest(professor.name, professor.campus, professor.labAddress, "", ProfessorMajorType.VISUAL)) }
            assertNull(service.getProfessor(id).profileImageUrl)
            assertEquals(professor.priority, service.getProfessor(id).priority)
        } finally { Files.deleteIfExists(Path.of("uploads", url.substringAfterLast('/'))) }
    }
}
