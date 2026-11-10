package com.dc2026.exhibition.project

import com.dc2026.exhibition.auth.domain.model.UserRole
import com.dc2026.exhibition.common.exception.BusinessException
import com.dc2026.exhibition.common.model.AuthUser
import com.dc2026.exhibition.designer.application.service.DesignerService
import com.dc2026.exhibition.designer.domain.model.DesignerMajorType
import com.dc2026.exhibition.designer.presentation.dto.CreateDesignerRequest
import com.dc2026.exhibition.project.application.service.ProjectService
import com.dc2026.exhibition.project.application.service.HashtagCleanupService
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import java.util.concurrent.TimeoutException
import com.dc2026.exhibition.project.domain.exception.ProjectErrorCode
import com.dc2026.exhibition.project.domain.model.ProjectType
import com.dc2026.exhibition.project.domain.model.ProjectFileType
import com.dc2026.exhibition.project.presentation.dto.*
import com.dc2026.exhibition.support.PostgreSqlTestConfiguration
import jakarta.persistence.EntityManager
import org.hibernate.Session
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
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
import org.springframework.transaction.annotation.Transactional
import org.springframework.dao.DataIntegrityViolationException
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.*

@SpringBootTest
@ActiveProfiles("integration")
@Import(PostgreSqlTestConfiguration::class)
class ProjectIntegrationTests {
    @Autowired private lateinit var service: ProjectService
    @Autowired private lateinit var cleanup: HashtagCleanupService
    @Autowired private lateinit var transactions: PlatformTransactionManager
    @Autowired private lateinit var designers: DesignerService
    @Autowired private lateinit var context: WebApplicationContext
    @Autowired private lateinit var jdbc: JdbcTemplate
    @Autowired private lateinit var em: EntityManager
    private lateinit var mvc: MockMvc
    private val actorId = UUID.randomUUID()
    private val videoId = "dQw4w9WgXcQ"
    private fun admin() = UsernamePasswordAuthenticationToken.authenticated(
        AuthUser(actorId, UserRole.ADMIN), null, listOf(SimpleGrantedAuthority("ROLE_ADMIN"))
    )
    @BeforeEach fun setup() {
        com.dc2026.exhibition.support.persistSessionAdmin(context, actorId)
        TestSecurityContextHolder.clearContext()
        mvc = MockMvcBuilders.webAppContextSetup(context).apply<DefaultMockMvcBuilder>(springSecurity()).build()
    }
    @AfterEach fun clearAuthentication() = TestSecurityContextHolder.clearContext()
    private fun <T> asAdmin(action: () -> T): T {
        SecurityContextHolder.getContext().authentication = admin()
        return try { action() } finally { TestSecurityContextHolder.clearContext() }
    }
    private fun owner() = asAdmin { designers.createDesigner(CreateDesignerRequest("owner-${UUID.randomUUID()}", "intro", DesignerMajorType.VISUAL, "English Name")) }
    private fun request(ownerId: UUID, title: String = "project-${UUID.randomUUID()}", files: List<CreateProjectFileRequest> = emptyList(), tags: List<String> = emptyList()) =
        CreateProjectRequest(designerId = ownerId, title = title, type = ProjectType.VISUAL, content = "본문", files = files, hashtags = tags)
    private fun create(ownerId: UUID = owner().id, title: String = "project-${UUID.randomUUID()}", files: List<CreateProjectFileRequest> = emptyList(), tags: List<String> = emptyList()) =
        asAdmin { service.create(request(ownerId, title, files, tags), actorId) }
    private fun update(project: ProjectDetailResponse, files: List<CreateProjectFileRequest>, tags: List<String>) =
        asAdmin { service.update(project.id, UpdateProjectRequest(title = project.title, type = project.type, content = "수정 본문", files = files, hashtags = tags), actorId) }
    private fun video(priority: Int = 0) = CreateProjectFileRequest(ProjectFileType.VIDEO, priority, "https://youtu.be/$videoId")
    private fun image(priority: Int = 1) = CreateProjectFileRequest(ProjectFileType.IMAGE, priority, "/api/images/project.png")
    private fun usageCount(id: UUID): Long = requireNotNull(jdbc.queryForObject(
        "select usage_count from hashtags where id = ?", Long::class.java, id))

    @Test fun `only public detail requests increment their own views and return the incremented project count`() {
        val owner = owner()
        val project = create(owner.id)
        fun views(table: String, id: UUID) = jdbc.queryForObject("select views from $table where id = ?", Long::class.java, id)
        assertEquals(0L, views("designers", owner.id))
        assertEquals(0L, service.getProject(project.id).views)
        designers.getDesigner(owner.id)
        for (path in listOf("/api/v1/projects", "/api/v1/designers", "/api/v1/projects/${project.id}/files",
            "/api/v1/designers/${owner.id}/contacts", "/api/v1/designers/${owner.id}/icons")) {
            mvc.perform(get(path)).andExpect(status().isOk)
        }
        assertEquals(0L, views("designers", owner.id))
        assertEquals(0L, views("projects", project.id))
        mvc.perform(get("/api/v1/projects/${project.id}"))
            .andExpect(status().isOk)
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.data.views").value(1))
        assertEquals(0L, views("designers", owner.id))
        mvc.perform(get("/api/v1/designers/${owner.id}")).andExpect(status().isOk)
        assertEquals(1L, views("designers", owner.id))
        assertEquals(1L, views("projects", project.id))
        mvc.perform(get("/admin/projects/${project.id}").with(authentication(admin()))).andExpect(status().isOk)
        mvc.perform(get("/admin/designers/${owner.id}").with(authentication(admin()))).andExpect(status().isOk)
        assertEquals(1L, views("designers", owner.id))
        assertEquals(1L, views("projects", project.id))
        mvc.perform(get("/api/v1/projects/${project.id}"))
            .andExpect(status().isOk)
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.data.views").value(2))
    }

    @Test fun `failed and rolled back public detail reads do not increase views`() {
        val owner = owner()
        val project = create(owner.id)
        assertFailsWith<IllegalStateException> {
            TransactionTemplate(transactions).execute {
                designers.getPublicDesigner(owner.id)
                service.getPublicProject(project.id)
                error("rollback")
            }
        }
        assertEquals(0L, jdbc.queryForObject("select views from designers where id = ?", Long::class.java, owner.id))
        assertEquals(0L, service.getProject(project.id).views)
        val deleted = create(owner.id)
        asAdmin { service.delete(deleted.id, actorId) }
        mvc.perform(get("/api/v1/projects/${deleted.id}")).andExpect(status().isNotFound)
        assertEquals(0L, jdbc.queryForObject("select views from projects where id = ?", Long::class.java, deleted.id))
        jdbc.update("update designers set deleted_at = now() where id = ?", owner.id)
        for (path in listOf("/api/v1/projects/${project.id}", "/api/v1/designers/${owner.id}",
            "/api/v1/projects/${UUID.randomUUID()}", "/api/v1/designers/${UUID.randomUUID()}")) {
            mvc.perform(get(path)).andExpect(status().isNotFound)
        }
        assertEquals(0L, jdbc.queryForObject("select views from designers where id = ?", Long::class.java, owner.id))
        assertEquals(0L, jdbc.queryForObject("select views from projects where id = ?", Long::class.java, project.id))
    }

    @Test fun `entity edits do not overwrite views with stale managed values`() {
        val owner = owner()
        val project = create(owner.id)
        asAdmin {
            TransactionTemplate(transactions).execute {
                val managedDesigner = em.find(com.dc2026.exhibition.designer.domain.entity.Designer::class.java, owner.id)
                val managedProject = em.find(com.dc2026.exhibition.project.domain.entity.Project::class.java, project.id)
                designers.getPublicDesigner(owner.id)
                service.getPublicProject(project.id)
                managedDesigner.description = "변경한 소개"
                managedProject.content = "변경한 본문"
                em.flush()
            }
        }
        assertEquals(1L, jdbc.queryForObject("select views from designers where id = ?", Long::class.java, owner.id))
        assertEquals(1L, service.getProject(project.id).views)
        assertEquals("변경한 소개", designers.getDesigner(owner.id).description)
        assertEquals("변경한 본문", service.getProject(project.id).content)
    }

    @Test fun `concurrent public details atomically increment views without lost updates`() {
        val owner = owner()
        val project = create(owner.id)
        val count = 8
        val ready = CountDownLatch(count)
        val start = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(count)
        try {
            val reads = (1..count).map { pool.submit<Long> {
                ready.countDown()
                check(start.await(10, TimeUnit.SECONDS))
                val views = service.getPublicProject(project.id).views
                designers.getPublicDesigner(owner.id)
                views
            } }
            assertTrue(ready.await(10, TimeUnit.SECONDS))
            start.countDown()
            assertEquals((1L..count.toLong()).toList(), reads.map { it.get(30, TimeUnit.SECONDS) }.sorted())
            assertEquals(count.toLong(), service.getProject(project.id).views)
            assertEquals(count.toLong(), jdbc.queryForObject("select views from designers where id = ?", Long::class.java, owner.id))
        } finally { start.countDown(); pool.shutdownNow() }
    }

    @Test fun `tag counts follow normalized links edits deletes reuse and transaction rollback`() {
        val name = UUID.randomUUID().toString().take(8)
        val first = create(tags = listOf(name, "#$name", name))
        val id = first.hashtags.single().hashtagId
        assertEquals(1L, usageCount(id))
        val second = create(tags = listOf(name))
        assertEquals(2L, usageCount(id))
        update(first, emptyList(), listOf(name))
        assertEquals(2L, usageCount(id))
        val newName = UUID.randomUUID().toString().take(8)
        val edited = update(first, emptyList(), listOf(newName))
        val newId = edited.hashtags.single().hashtagId
        assertEquals(1L, usageCount(id))
        assertEquals(1L, usageCount(newId))
        asAdmin { service.delete(second.id, actorId) }
        assertEquals(0L, usageCount(id))
        val reused = create(tags = listOf(name))
        assertEquals(id, reused.hashtags.single().hashtagId)
        assertEquals(1L, usageCount(id))
        assertFailsWith<IllegalStateException> {
            TransactionTemplate(transactions).execute {
                update(reused, emptyList(), listOf(newName))
                error("Roll back both tag links and counters")
            }
        }
        assertEquals(id, service.getProject(reused.id).hashtags.single().hashtagId)
        assertEquals(1L, usageCount(id))
        assertEquals(1L, usageCount(newId))
    }

    @Test fun `one designer contributes once until their last project stops using the tag`() {
        val owner = owner()
        val name = UUID.randomUUID().toString().take(8)
        val first = create(owner.id, tags = listOf(name))
        val second = create(owner.id, tags = listOf(name))
        val third = create(owner.id, tags = listOf(name))
        val id = first.hashtags.single().hashtagId
        assertEquals(1L, usageCount(id))
        update(first, emptyList(), emptyList())
        assertEquals(1L, usageCount(id))
        asAdmin { service.delete(second.id, actorId) }
        assertEquals(1L, usageCount(id))
        asAdmin { service.delete(third.id, actorId) }
        assertEquals(0L, usageCount(id))
        create(owner.id, tags = listOf(name))
        assertEquals(1L, usageCount(id))
    }

    @Test fun `replacing a tag already used by the same designer does not increment it again`() {
        val owner = owner()
        val firstName = UUID.randomUUID().toString().take(8)
        val secondName = UUID.randomUUID().toString().take(8)
        val first = create(owner.id, tags = listOf(firstName))
        val second = create(owner.id, tags = listOf(secondName))
        val firstId = first.hashtags.single().hashtagId
        val secondId = second.hashtags.single().hashtagId
        update(first, emptyList(), listOf(secondName))
        assertEquals(0L, usageCount(firstId))
        assertEquals(1L, usageCount(secondId))
        update(second, emptyList(), listOf(firstName))
        assertEquals(1L, usageCount(firstId))
        assertEquals(1L, usageCount(secondId))
    }

    @Test fun `same designer concurrent first connections and last removals contribute exactly once`() {
        val owner = owner()
        val name = UUID.randomUUID().toString().take(8)
        val pool = Executors.newFixedThreadPool(2)
        try {
            val ready = CountDownLatch(2)
            val start = CountDownLatch(1)
            val creations = (1..2).map { pool.submit<ProjectDetailResponse> {
                ready.countDown()
                check(start.await(10, TimeUnit.SECONDS))
                create(owner.id, tags = listOf(name))
            } }
            assertTrue(ready.await(10, TimeUnit.SECONDS))
            start.countDown()
            val results = creations.map { it.get(20, TimeUnit.SECONDS) }
            val id = results.first().hashtags.single().hashtagId
            assertEquals(1L, usageCount(id))
            val deleteReady = CountDownLatch(2)
            val deleteStart = CountDownLatch(1)
            val deletions = results.map { result -> pool.submit {
                deleteReady.countDown()
                check(deleteStart.await(10, TimeUnit.SECONDS))
                asAdmin { service.delete(result.id, actorId) }
            } }
            assertTrue(deleteReady.await(10, TimeUnit.SECONDS))
            deleteStart.countDown()
            deletions.forEach { it.get(20, TimeUnit.SECONDS) }
            assertEquals(0L, usageCount(id))
        } finally { pool.shutdownNow() }
    }

    @Test fun `hashtag list orders usage descending with stable Korean ties and filtered pagination`() {
        val prefix = UUID.randomUUID().toString().take(5)
        val names = listOf("가", "나", "다", "라").map { "$prefix$it" }
        create(tags = names.take(3))
        create(tags = names.subList(1, 3))
        val third = create(tags = listOf(names[2]))
        create(tags = listOf(names[0]))
        val unused = create(tags = listOf(names[3]))
        update(unused, emptyList(), emptyList())
        val firstPage = service.getHashtags(0, 2, prefix)
        assertEquals(listOf(names[2], names[0]), firstPage.content.map { it.name })
        assertEquals(4L, firstPage.totalElements)
        assertEquals(2, firstPage.totalPages)
        assertTrue(firstPage.hasNext)
        val lastPage = service.getHashtags(1, 2, prefix)
        assertEquals(listOf(names[1], names[3]), lastPage.content.map { it.name })
        assertFalse(lastPage.hasNext)
        mvc.perform(get("/api/v1/hashtags").param("keyword", prefix).param("size", "2"))
            .andExpect(status().isOk)
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.data.content[0].name").value(names[2]))
        asAdmin { service.delete(third.id, actorId) }
        assertEquals(names, service.getHashtags(0, 20, prefix).content.map { it.name })
    }

    @Test fun `designer cascade deletion only removes its own usage of shared tags`() {
        val firstOwner = owner()
        val secondOwner = owner()
        val name = UUID.randomUUID().toString().take(8)
        val first = create(firstOwner.id, tags = listOf(name))
        create(firstOwner.id, tags = listOf(name))
        create(secondOwner.id, tags = listOf(name))
        val id = first.hashtags.single().hashtagId
        assertEquals(2L, usageCount(id))
        asAdmin { designers.deleteDesigner(firstOwner.id, actorId) }
        assertEquals(1L, usageCount(id))
        asAdmin { designers.deleteDesigner(secondOwner.id, actorId) }
        assertEquals(0L, usageCount(id))
    }

    @Test fun `concurrent project deletions atomically decrement a shared tag to zero`() {
        val name = UUID.randomUUID().toString().take(8)
        val first = create(tags = listOf(name))
        val second = create(tags = listOf(name))
        val id = first.hashtags.single().hashtagId
        assertEquals(2L, usageCount(id))
        val ready = CountDownLatch(2)
        val start = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(2)
        try {
            val deletions = listOf(first, second).map { project -> pool.submit {
                ready.countDown()
                check(start.await(10, TimeUnit.SECONDS))
                asAdmin { service.delete(project.id, actorId) }
            } }
            assertTrue(ready.await(10, TimeUnit.SECONDS))
            start.countDown()
            deletions.forEach { it.get(20, TimeUnit.SECONDS) }
            assertEquals(0L, usageCount(id))
        } finally { start.countDown(); pool.shutdownNow() }
    }

    @Test fun `concurrent opposite tag edits preserve both usage counts without deadlocks`() {
        val firstName = UUID.randomUUID().toString().take(8)
        val secondName = UUID.randomUUID().toString().take(8)
        val first = create(tags = listOf(firstName))
        val second = create(tags = listOf(secondName))
        val ready = CountDownLatch(2)
        val start = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(2)
        try {
            val writes = listOf(first to secondName, second to firstName).map { (project, name) ->
                pool.submit {
                    ready.countDown()
                    check(start.await(10, TimeUnit.SECONDS))
                    update(project, emptyList(), listOf(name))
                }
            }
            assertTrue(ready.await(10, TimeUnit.SECONDS))
            start.countDown()
            writes.forEach { it.get(20, TimeUnit.SECONDS) }
            assertEquals(1L, usageCount(first.hashtags.single().hashtagId))
            assertEquals(1L, usageCount(second.hashtags.single().hashtagId))
        } finally { start.countDown(); pool.shutdownNow() }
    }

    @Test fun `admin CRUD renders YouTube iframe and never exposes a designer update control`() {
        val owner = owner()
        mvc.perform(get("/admin/projects/new").with(authentication(admin()))).andExpect(status().isOk)
        val created = mvc.perform(post("/admin/projects").with(authentication(admin())).with(csrf())
            .param("designerId", owner.id.toString()).param("title", "<작품-${UUID.randomUUID()}>")
            .param("type", "VISUAL").param("content", "본문").param("hashtags", "공유, #전시")
            .param("boothImageUrl", "/api/images/admin-booth.png")
            .param("url", "https://example.com/created")
            .param("files[0].fileType", "VIDEO").param("files[0].priority", "0").param("files[0].url", "https://youtu.be/$videoId"))
            .andExpect(status().is3xxRedirection).andReturn().response.redirectedUrl!!
        val id = UUID.fromString(created.substringAfterLast('/'))
        val page = mvc.perform(get(created).with(authentication(admin()))).andExpect(status().isOk).andReturn().response.contentAsString
        assertTrue(page.contains("https://www.youtube.com/embed/$videoId"))
        assertTrue(page.contains("&lt;작품-"))
        assertTrue(!page.contains("name=\"designerId\""))
        assertTrue(page.contains("value=\"/api/images/admin-booth.png\""))
        assertEquals("/api/images/admin-booth.png", service.getProject(id).boothImageUrl)
        assertTrue(page.contains("value=\"https://example.com/created\""))
        assertEquals("https://example.com/created", service.getProject(id).url)
        val other = owner()
        mvc.perform(post(created).with(authentication(admin())).with(csrf()).param("designerId", other.id.toString())
            .param("title", "수정-${UUID.randomUUID()}").param("type", "DS").param("content", "수정 본문")
            .param("boothImageUrl", "/api/images/updated-booth.png").param("url", "https://example.com/updated"))
            .andExpect(status().is3xxRedirection)
        val edited = service.getProject(id)
        assertEquals(owner.id, edited.designer.id)
        assertEquals(ProjectType.DS, edited.type)
        assertEquals("/api/images/updated-booth.png", edited.boothImageUrl)
        assertEquals("https://example.com/updated", edited.url)
        assertTrue(edited.files.isEmpty())
        mvc.perform(get("/admin/projects").with(authentication(admin()))).andExpect(status().isOk)
        mvc.perform(get("/api/v1/projects/$id")).andExpect(status().isOk)
        mvc.perform(post("$created/delete").with(authentication(admin())).with(csrf())).andExpect(status().is3xxRedirection)
        assertEquals(1, jdbc.queryForObject("select count(*) from projects where id = ? and deleted_at is not null", Int::class.java, id))
        mvc.perform(get("/api/v1/projects/$id")).andExpect(status().isNotFound)
    }

    @Test fun `shortcut URL is nullable persisted editable and only exposed in project detail`() {
        val owner = owner()
        val existing = create(owner.id)
        assertNull(existing.url)
        val project = asAdmin { service.create(request(owner.id).copy(url = " https://example.com/work?q=1#demo "), actorId) }
        assertEquals("https://example.com/work?q=1#demo", project.url)
        assertEquals(project.url, jdbc.queryForObject("select url from projects where id = ?", String::class.java, project.id))
        mvc.perform(get("/api/v1/projects/${project.id}")).andExpect(status().isOk)
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.data.url").value(project.url))
        mvc.perform(get("/api/v1/projects").param("designerId", owner.id.toString())).andExpect(status().isOk)
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.data.content[*].url").isEmpty)
        mvc.perform(get("/api/v1/designers/${owner.id}")).andExpect(status().isOk)
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.data.projects[*].url").isEmpty)

        val request = UpdateProjectRequest(project.title, project.type, emptyList(), "Body", url = "http://example.com/updated")
        assertEquals(request.url, asAdmin { service.update(project.id, request, actorId) }.url)
        assertNull(asAdmin { service.update(project.id, request.copy(url = " "), actorId) }.url)
        assertNull(jdbc.queryForObject("select url from projects where id = ?", String::class.java, project.id))
        assertNull(asAdmin { service.update(project.id, request.copy(url = null), actorId) }.url)
    }

    @Test fun `thumbnail must be an image and media counts are limited on create and update`() {
        val ownerId = owner().id
        val images = (0 until 10).map { CreateProjectFileRequest(ProjectFileType.IMAGE, it, "/api/images/$it.png") }
        val project = asAdmin { service.create(request(ownerId, "limits-${UUID.randomUUID()}", images, emptyList())
            .copy(thumbnailUrl = images[0].url), actorId) }
        assertEquals(images[0].url, project.thumbnailUrl)
        assertEquals(images[0].url, service.getProjects(0, 20, ownerId, null).content.single().thumbnailUrl)
        for (invalid in listOf(
            images + CreateProjectFileRequest(ProjectFileType.IMAGE, 10, "/api/images/extra.png"),
            listOf(video(0), CreateProjectFileRequest(ProjectFileType.VIDEO, 1, "https://youtu.be/abcdefghijk"))
        )) {
            assertFailsWith<BusinessException> { create(ownerId = ownerId, files = invalid) }
            assertFailsWith<BusinessException> { update(project, invalid, emptyList()) }
        }
        assertFailsWith<BusinessException> {
            asAdmin { service.update(project.id, UpdateProjectRequest(project.title, project.type, listOf(video()), "body",
                thumbnailUrl = "https://www.youtube.com/watch?v=$videoId"), actorId) }
        }
        assertFailsWith<BusinessException> {
            asAdmin { service.update(project.id, UpdateProjectRequest(project.title, project.type, images.drop(1), "body",
                thumbnailUrl = images[0].url), actorId) }
        }
        update(project, images.drop(1), emptyList())
        assertNull(service.getProject(project.id).thumbnailUrl)
    }

    @Test fun `booth image is stored independently and returned by project list and detail`() {
        val ownerId = owner().id
        val boothUrl = "/api/images/booth.png"
        val created = asAdmin {
            service.create(request(ownerId, "booth-${UUID.randomUUID()}").copy(boothImageUrl = " $boothUrl "), actorId)
        }
        assertEquals(boothUrl, created.boothImageUrl)
        assertNull(created.thumbnailUrl)
        assertEquals(boothUrl, service.getProjects(0, 20, ownerId, null).content.single().boothImageUrl)

        val updatedUrl = "https://images.example.com/booth.png"
        val updated = asAdmin {
            service.update(created.id, UpdateProjectRequest(
                created.title, created.type, emptyList(), created.content,
                thumbnailUrl = created.thumbnailUrl, boothImageUrl = updatedUrl
            ), actorId)
        }
        assertEquals(updatedUrl, updated.boothImageUrl)
        assertEquals(created.thumbnailUrl, updated.thumbnailUrl)
        assertEquals(updatedUrl, service.getProjects(0, 20, ownerId, null).content.single().boothImageUrl)

        val cleared = asAdmin {
            service.update(created.id, UpdateProjectRequest(
                updated.title, updated.type, emptyList(), updated.content,
                thumbnailUrl = updated.thumbnailUrl, boothImageUrl = "  "
            ), actorId)
        }
        assertNull(cleared.boothImageUrl)
        assertNull(service.getProjects(0, 20, ownerId, null).content.single().boothImageUrl)
    }

    @Test fun `booth image only accepts local image paths or safe HTTP URLs`() {
        val ownerId = owner().id
        for (invalid in listOf("javascript:alert(1)", "/api/images/../secret.png", "https://user:pass@example.com/image.png")) {
            assertFailsWith<BusinessException> {
                asAdmin { service.create(request(ownerId, "invalid-booth-${UUID.randomUUID()}").copy(boothImageUrl = invalid), actorId) }
            }
        }
    }

    @Test fun `file ordering replacement and tags preserve unchanged ids and soft deleted history`() {
        val project = create(files = listOf(image(1), video(0)), tags = listOf("#t${UUID.randomUUID().toString().take(8)}", " shared "))
        assertEquals(listOf(ProjectFileType.VIDEO, ProjectFileType.IMAGE), project.files.map { it.fileType })
        assertEquals("https://www.youtube.com/watch?v=$videoId", project.files.first().url)
        assertEquals("https://www.youtube.com/embed/$videoId", project.files.first().embedUrl)
        val same = update(project, listOf(video(0), image(1)), project.hashtags.map { it.hashtagName })
        assertEquals(project.files.map { it.id }, same.files.map { it.id })
        assertEquals(project.hashtags.map { it.id }, same.hashtags.map { it.id })
        val changed = update(project, listOf(image(0), video(1)), listOf("n${UUID.randomUUID().toString().take(8)}"))
        assertEquals(listOf(ProjectFileType.IMAGE, ProjectFileType.VIDEO), changed.files.map { it.fileType })
        for (file in project.files) assertEquals(1, jdbc.queryForObject("select count(*) from project_files where id = ? and deleted_at is not null", Int::class.java, file.id))
        for (tag in project.hashtags) assertEquals(1, jdbc.queryForObject("select count(*) from project_hashtags where id = ? and deleted_at is not null", Int::class.java, tag.id))
        update(project, listOf(video(0), image(1)), project.hashtags.map { it.hashtagName })
        asAdmin { service.delete(project.id, actorId) }
        assertEquals(0, jdbc.queryForObject("select count(*) from project_files where project_id = ? and deleted_at is null", Int::class.java, project.id))
        assertEquals(0, jdbc.queryForObject("select count(*) from project_hashtags where project_id = ? and deleted_at is null", Int::class.java, project.id))
        for (tag in project.hashtags) assertEquals(1, jdbc.queryForObject("select count(*) from hashtags where id = ? and deleted_at is null", Int::class.java, tag.hashtagId))
    }

    @Test fun `active title uniqueness rejects duplicates and allows title recreation after soft delete`() {
        val owner = owner()
        val project = create(owner.id)
        assertEquals(ProjectErrorCode.DUPLICATE_TITLE, assertFailsWith<BusinessException> { create(owner.id, project.title) }.errorCode)
        assertFailsWith<DataIntegrityViolationException> {
            jdbc.update("insert into projects (id,designer_id,title,type,content,views) values (?,?,?,'VISUAL','body',0)", UUID.randomUUID(), owner.id, project.title)
        }
        asAdmin { service.delete(project.id, actorId) }
        assertNotEquals(project.id, create(owner.id, project.title).id)
    }

    @Test fun `invalid video duplicate priorities and duplicate normalized URLs roll back creation`() {
        val owner = owner()
        val title = "invalid-${UUID.randomUUID()}"
        for (files in listOf(
            listOf(CreateProjectFileRequest(ProjectFileType.VIDEO, 0, "https://evil.example/video")),
            listOf(video(0), image(0)),
            listOf(video(0), CreateProjectFileRequest(ProjectFileType.VIDEO, 1, "https://www.youtube.com/watch?v=$videoId")),
            listOf(image(-1)), listOf(CreateProjectFileRequest(ProjectFileType.IMAGE, 0, "javascript:alert(1)"))
        )) assertFailsWith<BusinessException> { create(owner.id, title, files) }
        assertEquals(0, jdbc.queryForObject("select count(*) from projects where title = ?", Int::class.java, title))
    }

    @Test @Transactional fun `public filters pagination details tags and files use DTO projection without Entity loading`() {
        val owner = owner()
        val first = create(owner.id, "z-${UUID.randomUUID()}", files = listOf(video(), image()), tags = listOf("filter-${UUID.randomUUID().toString().take(3)}"))
        val second = create(owner.id, "a-${UUID.randomUUID()}")
        jdbc.update("update projects set created_at = '2020-01-01T00:00:00Z' where id = ?", first.id)
        jdbc.update("update projects set created_at = '2021-01-01T00:00:00Z' where id = ?", second.id)
        em.clear()
        val page = service.getProjects(0, 1, owner.id, ProjectType.VISUAL)
        assertEquals(2L, page.totalElements)
        assertEquals(second.id, page.content.single().id)
        assertTrue(page.hasNext)
        assertEquals(first.id, service.getProjects(1, 1, owner.id, null).content.single().id)
        assertEquals(2, service.getFiles(first.id).size)
        assertEquals(owner.id, service.getProject(first.id).designer.id)
        assertEquals(1, service.getHashtags(0, 100, first.hashtags.single().hashtagName).content.size)
        assertTrue(asAdmin { service.getDesignerOptions() }.any { it.id == owner.id })
        assertEquals(0, em.unwrap(Session::class.java).statistics.entityCount)
        val json = mvc.perform(get("/api/v1/projects/${first.id}/files")).andExpect(status().isOk).andReturn().response.contentAsString
        assertTrue(json.contains("https://www.youtube.com/embed/$videoId"))
        mvc.perform(get("/api/v1/hashtags").param("keyword", "filter-")).andExpect(status().isOk)
    }

    @Test fun `project list returns summary DTO and filters type with stable title sorting`() {
        val owner = owner()
        val a = create(owner.id, "summary-a-${UUID.randomUUID()}")
        val b = asAdmin { service.create(request(owner.id, "summary-b-${UUID.randomUUID()}").copy(type = ProjectType.DS,
            thumbnailUrl = null, boothImageUrl = "/api/images/booth.png"), actorId) }
        val c = create(owner.id, "summary-c-${UUID.randomUUID()}")

        val all = service.getProjects(0, 20, owner.id, null)
        assertEquals(listOf(a.title, b.title, c.title), all.content.map { it.title })
        assertEquals(listOf(a.id, b.id, c.id), all.content.map { it.id })
        assertEquals(owner.id, all.content[0].designerId)
        assertEquals("English Name", all.content[0].designerEnglishName)
        assertEquals("/api/images/booth.png", all.content[1].boothImageUrl)
        assertEquals(3L, all.totalElements)
        val designerDetail = designers.getDesigner(owner.id)
        assertEquals(listOf(a.id, b.id, c.id), designerDetail.projects.map { it.id })
        assertEquals("English Name", designerDetail.projects.first().designerEnglishName)

        val descending = service.getProjects(0, 20, owner.id, null, "title,desc")
        assertEquals(listOf(c.title, b.title, a.title), descending.content.map { it.title })
        val filtered = service.getProjects(0, 20, owner.id, ProjectType.DS)
        assertEquals(listOf(b.id), filtered.content.map { it.id })
        assertEquals(1L, filtered.totalElements)
        assertFailsWith<BusinessException> { service.getProjects(0, 20, owner.id, null, "createdAt,desc") }

        mvc.perform(get("/api/v1/projects").param("designerId", owner.id.toString()).param("sort", "title,desc"))
            .andExpect(status().isOk)
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.data.content[0].designerEnglishName").value("English Name"))
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.data.content[0].designerId").value(owner.id.toString()))
    }

    @Test fun `designer detail projects use C collation for Korean title ordering`() {
        val owner = owner()
        val suffix = UUID.randomUUID().toString()
        val titles = listOf("하늘", "나무", "가방", "다리", "가구")
        titles.forEach { create(owner.id, "$it-$suffix") }
        assertEquals(listOf("가구", "가방", "나무", "다리", "하늘").map { "$it-$suffix" },
            designers.getDesigner(owner.id).projects.map { it.title })
    }

    @Test fun `keyword matches designer names and active tags without duplicating projects or totals`() {
        val owner = owner()
        val key = UUID.randomUUID().toString().take(6)
        val first = create(owner.id, "a-${UUID.randomUUID()}", tags = listOf("${key}A", "${key}B"))
        val second = create(owner.id, "b-${UUID.randomUUID()}", tags = listOf("${key}A"))
        val removed = create(owner.id, tags = listOf("${key}A"))
        update(removed, emptyList(), emptyList())
        val hidden = create(owner.id, tags = listOf("${key}C"))
        jdbc.update("update hashtags set deleted_at = now() where id = ?", hidden.hashtags.single().hashtagId)
        val firstPage = service.getProjects(0, 1, owner.id, ProjectType.VISUAL, keyword = key.uppercase())
        assertEquals(listOf(first.id), firstPage.content.map { it.id })
        assertEquals(2L, firstPage.totalElements)
        assertEquals(2, firstPage.totalPages)
        assertTrue(firstPage.hasNext)
        val secondPage = service.getProjects(1, 1, owner.id, ProjectType.VISUAL, keyword = key)
        assertEquals(listOf(second.id), secondPage.content.map { it.id })
        assertFalse(secondPage.hasNext)
        assertTrue(service.getProjects(0, 20, owner.id, ProjectType.DS, keyword = key).content.isEmpty())
        assertEquals(2L, service.getProjects(0, 20, owner.id, null, keyword = key,
            hashtagId = second.hashtags.single().hashtagId).totalElements)
        val nameKey = "검색-$key"
        val englishKey = "Author-$key"
        jdbc.update("update designers set name = ?, english_name = ? where id = ?", nameKey, englishKey, owner.id)
        for (keyword in listOf(nameKey, englishKey.lowercase())) {
            assertEquals(4L, service.getProjects(0, 20, owner.id, null, keyword = keyword).totalElements)
        }
        jdbc.update("update designers set deleted_at = now() where id = ?", owner.id)
        assertEquals(0L, service.getProjects(0, 20, owner.id, null, keyword = key).totalElements)
    }

    @Test fun `project search combines title type tag and pagination with filtered totals`() {
        val owner = owner()
        val tag = UUID.randomUUID().toString().take(10)
        val a = create(owner.id, "Alpha Search-${UUID.randomUUID()}", tags = listOf(tag))
        val b = create(owner.id, "Beta SEARCH-${UUID.randomUUID()}", tags = listOf(tag))
        create(owner.id, "Other-${UUID.randomUUID()}", tags = listOf(tag))
        create(owner.id, "Search untagged-${UUID.randomUUID()}")
        asAdmin { service.create(request(owner.id, "Search DS-${UUID.randomUUID()}", tags = listOf(tag))
            .copy(type = ProjectType.DS), actorId) }
        val tagId = a.hashtags.single().hashtagId
        val first = service.getProjects(0, 1, owner.id, ProjectType.VISUAL, "title,desc", " search ", tagId)
        assertEquals(listOf(b.id), first.content.map { it.id })
        assertEquals(2L, first.totalElements)
        assertEquals(2, first.totalPages)
        assertTrue(first.hasNext)
        val last = service.getProjects(1, 1, owner.id, ProjectType.VISUAL, "title,desc", "search", tagId)
        assertEquals(listOf(a.id), last.content.map { it.id })
        assertFalse(last.hasNext)
        assertEquals(2L, last.totalElements)
        assertTrue(service.getProjects(0, 20, owner.id, null, keyword = "search", hashtagId = UUID.randomUUID()).content.isEmpty())
        assertEquals(5L, service.getProjects(0, 20, owner.id, null, keyword = "   ").totalElements)
        val literal = create(owner.id, "literal%_-${UUID.randomUUID()}")
        assertEquals(listOf(literal.id), service.getProjects(0, 20, owner.id, null, keyword = "%_").content.map { it.id })
        mvc.perform(get("/api/v1/projects").param("designerId", owner.id.toString())
            .param("keyword", "search").param("hashtagId", tagId.toString()).param("type", "VISUAL")
            .param("sort", "title,desc").param("size", "1"))
            .andExpect(status().isOk)
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.data.totalElements").value(2))
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.data.hasNext").value(true))
        mvc.perform(get("/api/v1/projects").param("hashtagId", "invalid")).andExpect(status().isBadRequest)
        mvc.perform(get("/api/v1/projects").param("keyword", "a".repeat(256))).andExpect(status().isBadRequest)
        jdbc.update("update project_hashtags set deleted_at = now() where project_id = ?", a.id)
        assertEquals(1L, service.getProjects(0, 20, owner.id, ProjectType.VISUAL, keyword = "search", hashtagId = tagId).totalElements)
        jdbc.update("update hashtags set deleted_at = now() where id = ?", tagId)
        assertEquals(0L, service.getProjects(0, 20, owner.id, null, hashtagId = tagId).totalElements)
    }

    @Test fun `validation ADMIN CSRF and missing designer guards preserve existing project`() {
        val owner = owner()
        val invalid = mvc.perform(post("/admin/projects").with(authentication(admin())).with(csrf())
            .param("title", "보존 제목").param("type", "VISUAL").param("content", "보존 본문"))
            .andExpect(status().isOk).andReturn().response.contentAsString
        assertTrue(invalid.contains("디자이너를 선택해주세요"))
        assertTrue(invalid.contains("보존 제목"))
        mvc.perform(post("/admin/projects").with(anonymous()).with(csrf())).andExpect(status().is3xxRedirection)
        mvc.perform(post("/admin/projects").with(user("viewer").roles("USER")).with(csrf())).andExpect(status().isForbidden)
        mvc.perform(post("/admin/projects").with(authentication(admin()))).andExpect(status().isForbidden)
        for ((field, value) in listOf("page" to "-1", "size" to "101", "type" to "INVALID", "designerId" to "invalid")) {
            mvc.perform(get("/api/v1/projects").param(field, value)).andExpect(status().isBadRequest)
        }
        mvc.perform(post("/api/v1/projects")).andExpect(status().isMethodNotAllowed)
        assertFailsWith<BusinessException> { create(UUID.randomUUID()) }
        val project = create(owner.id, files = listOf(video()))
        val errorPage = mvc.perform(post("/admin/projects/${project.id}").with(authentication(admin())).with(csrf())
            .param("title", project.title).param("type", "VISUAL").param("content", "변경되지 않을 본문")
            .param("files[0].fileType", "VIDEO").param("files[0].priority", "0").param("files[0].url", "https://evil.example/x"))
            .andExpect(status().isOk).andReturn().response.contentAsString
        assertTrue(errorPage.contains("올바른 YouTube"))
        assertEquals("본문", service.getProject(project.id).content)
    }

    @Test fun `content and hashtag limits apply on create and update`() {
        val ownerId = owner().id
        val tags = listOf("#" + "가".repeat(10), "디자인", "전시")
        val valid = request(ownerId, tags = tags).copy(content = "가".repeat(500))
        val project = asAdmin { service.create(valid, actorId) }
        assertEquals(500, project.content.length)
        assertEquals(3, project.hashtags.size)
        assertTrue(project.hashtags.any { it.hashtagName == "가".repeat(10) })
        asAdmin { service.update(project.id, UpdateProjectRequest(project.title, project.type,
            emptyList(), valid.content, tags), actorId) }
        for (invalid in listOf(valid.copy(content = "가".repeat(501)),
            valid.copy(hashtags = listOf("가".repeat(11))),
            valid.copy(hashtags = listOf("하나", "둘", "셋", "넷")))) {
            assertFailsWith<BusinessException> { asAdmin { service.create(invalid.copy(title = UUID.randomUUID().toString()), actorId) } }
            assertFailsWith<BusinessException> { asAdmin { service.update(project.id,
                UpdateProjectRequest(project.title, project.type, emptyList(), invalid.content, invalid.hashtags), actorId) } }
        }
        assertEquals(valid.content, service.getProject(project.id).content)
        assertEquals(3, service.getProject(project.id).hashtags.size)
    }

    @Test fun `backoffice rejects overlong content and invalid hashtags without saving`() {
        val ownerId = owner().id
        for ((content, tags, message) in listOf(
            Triple("가".repeat(501), "전시", "작품 설명은 500자 이하"),
            Triple("본문", "가".repeat(11), "해시태그는 최대 3개"),
            Triple("본문", "하나, 둘, 셋, 넷", "해시태그는 최대 3개")
        )) {
            val title = "invalid-${UUID.randomUUID()}"
            val page = mvc.perform(post("/admin/projects").with(authentication(admin())).with(csrf())
                .param("designerId", ownerId.toString()).param("title", title).param("type", "VISUAL")
                .param("content", content).param("hashtags", tags))
                .andExpect(status().isOk).andReturn().response.contentAsString
            assertTrue(page.contains(message))
            assertEquals(0, jdbc.queryForObject("select count(*) from projects where title = ?", Int::class.java, title))
        }
    }

    @Test fun `shared hashtag creation is safe across concurrent projects with different designers`() {
        val owners = listOf(owner(), owner())
        val tag = "s${UUID.randomUUID().toString().take(8)}"
        val ready = CountDownLatch(2)
        val start = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(2)
        try {
            val requests = owners.map { owner -> pool.submit<ProjectDetailResponse> {
                ready.countDown()
                check(start.await(10, TimeUnit.SECONDS))
                create(owner.id, tags = listOf(tag))
            } }
            assertTrue(ready.await(10, TimeUnit.SECONDS))
            start.countDown()
            val results = requests.map { it.get(20, TimeUnit.SECONDS) }
            assertEquals(1, results.map { it.hashtags.single().hashtagId }.distinct().size)
            assertEquals(2L, usageCount(results.first().hashtags.single().hashtagId))
            assertEquals(1, jdbc.queryForObject("select count(*) from hashtags where name = ? and deleted_at is null", Int::class.java, tag))
        } finally { start.countDown(); pool.shutdownNow() }
    }

    @Test fun `cleanup deletes only unused tags and a cleaned name can be reused`() {
        fun tag() = UUID.randomUUID().toString().take(10)
        val owner = owner()
        val kept = create(owner.id, tags = listOf(tag()))
        val removed = create(owner.id, tags = listOf(tag()))
        val removedTag = removed.hashtags.single()
        update(removed, emptyList(), emptyList())
        val deletedProject = create(owner.id, tags = listOf(tag()))
        asAdmin { service.delete(deletedProject.id, actorId) }
        val hiddenOwner = owner()
        val hidden = create(hiddenOwner.id, tags = listOf(tag()))
        // 삭제된 디자이너·프로젝트의 잔여 활성 연결은 사용 횟수에서 제외
        jdbc.update("update designers set deleted_at = now() where id = ?", hiddenOwner.id)
        val stale = create(owner.id, tags = listOf(tag()))
        jdbc.update("update projects set deleted_at = now() where id = ?", stale.id)
        val sharedName = tag()
        val shared = create(owner.id, tags = listOf(sharedName))
        val other = create(owner.id, tags = listOf(sharedName))
        update(shared, emptyList(), emptyList())

        cleanup.cleanup()
        for (project in listOf(removed, deletedProject, hidden, stale)) {
            val id = project.hashtags.single().hashtagId
            assertEquals(1, jdbc.queryForObject("select count(*) from hashtags where id = ? and deleted_at is not null and deleted_by is null and updated_by is null and updated_at is not null", Int::class.java, id))
        }
        for (project in listOf(kept, other)) {
            assertEquals(1, jdbc.queryForObject("select count(*) from hashtags where id = ? and deleted_at is null", Int::class.java, project.hashtags.single().hashtagId))
        }
        assertTrue(service.getHashtags(0, 20, removedTag.hashtagName).content.isEmpty())
        val deletedAt = jdbc.queryForObject("select deleted_at from hashtags where id = ?", java.sql.Timestamp::class.java, removedTag.hashtagId)
        cleanup.cleanup()
        assertEquals(deletedAt, jdbc.queryForObject("select deleted_at from hashtags where id = ?", java.sql.Timestamp::class.java, removedTag.hashtagId))
        val reused = create(owner.id, tags = listOf(removedTag.hashtagName))
        assertNotEquals(removedTag.hashtagId, reused.hashtags.single().hashtagId)
        assertEquals(removedTag.hashtagName, reused.hashtags.single().hashtagName)
    }

    @Test fun `cleanup waits for in flight tag attachments and preserves the committed tag`() {
        val owner = owner()
        val name = UUID.randomUUID().toString().take(10)
        val old = create(owner.id, tags = listOf(name))
        update(old, emptyList(), emptyList())
        val attached = CountDownLatch(1)
        val commit = CountDownLatch(1)
        val cleaning = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(2)
        try {
            val writer = pool.submit<ProjectDetailResponse> {
                TransactionTemplate(transactions).execute {
                    val result = create(owner.id, tags = listOf(name))
                    attached.countDown()
                    check(commit.await(15, TimeUnit.SECONDS))
                    result
                }!!
            }
            assertTrue(attached.await(15, TimeUnit.SECONDS))
            val cleaner = pool.submit<Int> { cleaning.countDown(); cleanup.cleanup() }
            assertTrue(cleaning.await(10, TimeUnit.SECONDS))
            assertFailsWith<TimeoutException> { cleaner.get(300, TimeUnit.MILLISECONDS) }
            commit.countDown()
            val saved = writer.get(20, TimeUnit.SECONDS)
            cleaner.get(20, TimeUnit.SECONDS)
            assertEquals(old.hashtags.single().hashtagId, service.getProject(saved.id).hashtags.single().hashtagId)
        } finally { commit.countDown(); pool.shutdownNow() }
    }

    @Test fun `designer deletion racing project save cannot leave visible active children`() {
        val owner = owner()
        val ready = CountDownLatch(2)
        val start = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(2)
        try {
            val creation = pool.submit {
                ready.countDown()
                check(start.await(10, TimeUnit.SECONDS))
                try { create(owner.id, files = listOf(video()), tags = listOf("r${UUID.randomUUID().toString().take(8)}")) }
                catch (exception: BusinessException) { assertEquals(com.dc2026.exhibition.common.exception.CommonErrorCode.RESOURCE_NOT_FOUND, exception.errorCode) }
            }
            val deletion = pool.submit {
                ready.countDown()
                check(start.await(10, TimeUnit.SECONDS))
                asAdmin { designers.deleteDesigner(owner.id, actorId) }
            }
            assertTrue(ready.await(10, TimeUnit.SECONDS))
            start.countDown()
            creation.get(20, TimeUnit.SECONDS)
            deletion.get(20, TimeUnit.SECONDS)
            assertTrue(service.getProjects(0, 100, owner.id, null).content.isEmpty())
            assertEquals(0, jdbc.queryForObject("select count(*) from projects where designer_id = ? and deleted_at is null", Int::class.java, owner.id))
            assertEquals(0, jdbc.queryForObject("select count(*) from project_files f join projects p on p.id=f.project_id where p.designer_id = ? and f.deleted_at is null", Int::class.java, owner.id))
        } finally { start.countDown(); pool.shutdownNow() }
    }
}
