package com.dc2026.exhibition.professor

import com.dc2026.exhibition.auth.domain.model.UserRole
import com.dc2026.exhibition.common.exception.BusinessException
import com.dc2026.exhibition.common.model.AuthUser
import com.dc2026.exhibition.professor.application.service.ProfessorService
import com.dc2026.exhibition.professor.domain.model.ProfessorContactType
import com.dc2026.exhibition.professor.presentation.dto.*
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
import org.springframework.security.access.AccessDeniedException
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.*

@SpringBootTest
@ActiveProfiles("integration")
@Import(PostgreSqlTestConfiguration::class)
class ProfessorIntegrationTests {
    @Autowired private lateinit var service: ProfessorService
    @Autowired private lateinit var context: WebApplicationContext
    @Autowired private lateinit var jdbc: JdbcTemplate
    @Autowired private lateinit var em: EntityManager
    private lateinit var mvc: MockMvc
    private val actorId = UUID.randomUUID()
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
    private fun create(campus: String = UUID.randomUUID().toString()) =
        asAdmin { service.create(CreateProfessorRequest("교수-${UUID.randomUUID()}", campus, "연구실", primaryMajor = "Design")) }
    private fun mutate(path: String, vararg fields: Pair<String, String>) = mvc.perform(
        post(path).with(authentication(admin())).with(csrf()).apply { fields.forEach { param(it.first, it.second) } }
    ).andExpect(status().is3xxRedirection).andReturn()

    @Test fun `text majors accept 64 characters reject overflow and allow clearing secondary major`() {
        val maximum = "가".repeat(64)
        val professor = asAdmin { service.create(CreateProfessorRequest("교수", "캠퍼스", "연구실", primaryMajor = maximum, secondaryMajor = maximum)) }
        assertEquals(maximum, service.getProfessor(professor.id).primaryMajor)
        assertEquals(maximum, service.getProfessor(professor.id).secondaryMajor)
        val json = mvc.perform(get("/api/v1/professors/${professor.id}"))
            .andExpect(status().isOk).andReturn().response.contentAsString
        assertTrue(json.contains("\"secondaryMajor\":\"$maximum\""))
        assertFalse(json.contains("\"majorType\""))
        for ((primary, secondary) in listOf(maximum + "가" to null, "주전공" to maximum + "가")) {
            assertFailsWith<BusinessException> { asAdmin { service.create(CreateProfessorRequest("교수", "캠퍼스", "연구실", primaryMajor = primary, secondaryMajor = secondary)) } }
            assertFailsWith<BusinessException> { asAdmin { service.update(professor.id, UpdateProfessorRequest("교수", "캠퍼스", "연구실", primaryMajor = primary, secondaryMajor = secondary)) } }
            for (path in listOf("/admin/professors", "/admin/professors/${professor.id}")) {
                val page = mvc.perform(post(path).with(authentication(admin())).with(csrf())
                    .param("name", "교수").param("campus", "캠퍼스").param("labAddress", "연구실")
                    .param("primaryMajor", primary).param("secondaryMajor", secondary.orEmpty()))
                    .andExpect(status().isOk).andReturn().response.contentAsString
                assertTrue(page.contains("notice-error"))
            }
        }
        mutate("/admin/professors/${professor.id}", "name" to "교수", "campus" to "캠퍼스", "labAddress" to "연구실",
            "primaryMajor" to maximum, "secondaryMajor" to maximum)
        assertEquals(maximum, service.getProfessor(professor.id).secondaryMajor)
        for (secondary in listOf("", "   ")) {
            mutate("/admin/professors/${professor.id}", "name" to "교수", "campus" to "캠퍼스", "labAddress" to "연구실",
                "primaryMajor" to maximum, "secondaryMajor" to secondary)
            assertNull(service.getProfessor(professor.id).secondaryMajor)
        }
        asAdmin { service.update(professor.id, UpdateProfessorRequest("교수", "캠퍼스", "연구실", primaryMajor = "브랜딩", secondaryMajor = " ")) }
        assertEquals("브랜딩", service.getProfessor(professor.id).primaryMajor)
        assertNull(service.getProfessor(professor.id).secondaryMajor)
    }

    @Test fun `text majors are persisted projected and editable with legacy unassigned support`() {
        for (major in listOf("시각디자인", "산업디자인", "브랜딩")) {
            val campus = UUID.randomUUID().toString()
            val professor = asAdmin { service.create(CreateProfessorRequest("교수", campus, "연구실", primaryMajor = major)) }
            assertEquals(major, service.getProfessor(professor.id).primaryMajor)
            assertEquals(major, service.getProfessors(0, 20, campus).content.single().primaryMajor)
            val json = mvc.perform(get("/api/v1/professors/${professor.id}"))
                .andExpect(status().isOk).andReturn().response.contentAsString
            assertTrue(json.contains("\"primaryMajor\":\"${major}\""))
            val listing = mvc.perform(get("/api/v1/professors").param("campus", campus))
                .andExpect(status().isOk).andReturn().response.contentAsString
            assertTrue(listing.contains("\"primaryMajor\":\"${major}\""))
            asAdmin { service.update(professor.id, UpdateProfessorRequest("교수", campus, "연구실", primaryMajor = "DS")) }
            assertEquals("DS", service.getProfessor(professor.id).primaryMajor)
        }
        val legacy = create()
        jdbc.update("update professors set primary_major = null where id = ?", legacy.id)
        assertNull(service.getProfessor(legacy.id).primaryMajor)
        val page = mvc.perform(get("/admin/professors").param("campus", legacy.campus).with(authentication(admin())))
            .andExpect(status().isOk).andReturn().response.contentAsString
        assertTrue(page.contains("미지정"))
        asAdmin { service.update(legacy.id, UpdateProfessorRequest(legacy.name, legacy.campus, legacy.labAddress, primaryMajor = "Design")) }
        assertEquals("Design", service.getProfessor(legacy.id).primaryMajor)
    }

    @Test fun `missing blank and oversized primary majors cannot be saved`() {
        val professor = create()
        assertFailsWith<BusinessException> { asAdmin { service.create(CreateProfessorRequest("교수", "캠퍼스", "연구실")) } }
        assertFailsWith<BusinessException> { asAdmin { service.update(professor.id, UpdateProfessorRequest(professor.name, professor.campus, professor.labAddress)) } }
        for (path in listOf("/admin/professors", "/admin/professors/${professor.id}")) {
            for (major in listOf("", "   ", "x".repeat(65))) {
                val page = mvc.perform(post(path).with(authentication(admin())).with(csrf())
                    .param("name", professor.name).param("campus", professor.campus).param("labAddress", professor.labAddress)
                    .param("profileImageUrl", "/api/images/retained.png")
                    .param("primaryMajor", major)).andExpect(status().isOk).andReturn().response.contentAsString
                assertTrue(page.contains("notice-error"))
                assertTrue(page.contains(professor.name))
                assertTrue(page.contains(professor.campus))
                assertTrue(page.contains("/api/images/retained.png"))
            }
        }
        assertEquals("Design", service.getProfessor(professor.id).primaryMajor)
        assertNull(service.getProfessor(professor.id).profileImageUrl)
    }

    @Test fun `admin professor and all contact types CRUD renders and cascade delete preserves rows`() {
        mvc.perform(get("/admin/professors/new").with(authentication(admin()))).andExpect(status().isOk)
        val created = mutate("/admin/professors", "name" to "<교수>", "campus" to "대구", "labAddress" to "연구실", "primaryMajor" to "VISUAL")
        val path = created.response.redirectedUrl!!
        val id = UUID.fromString(path.substringAfterLast('/'))
        for (type in ProfessorContactType.entries) {
            mutate("$path/contacts", "contactType" to type.name, "contactValue" to "연락처-${type.name}")
        }
        val contacts = service.getContacts(id)
        assertEquals(3, contacts.size)
        val contact = contacts.first()
        mutate("$path/contacts/${contact.id}", "contactType" to "EMAIL", "contactValue" to "professor@example.com")
        assertTrue(service.getContacts(id).any { it.contactValue == "professor@example.com" })
        val page = mvc.perform(get(path).with(authentication(admin()))).andExpect(status().isOk).andReturn().response.contentAsString
        assertTrue(page.contains("&lt;교수&gt;"))
        assertTrue(page.contains("professor@example.com"))
        mutate(path, "name" to "수정 교수", "campus" to "상주", "labAddress" to "수정 연구실", "primaryMajor" to "DS")
        assertEquals("상주", service.getProfessor(id).campus)
        assertEquals("수정 연구실", service.getProfessor(id).labAddress)
        assertEquals("DS", service.getProfessor(id).primaryMajor)
        mutate("$path/contacts/${contact.id}/delete")
        val firstDeletion = jdbc.queryForObject("select deleted_at from professor_contacts where id = ?", java.sql.Timestamp::class.java, contact.id)
        assertEquals(2, service.getContacts(id).size)
        mutate("$path/delete")
        assertEquals(1, jdbc.queryForObject("select count(*) from professors where id = ? and deleted_at is not null and deleted_by = ?", Int::class.java, id, actorId))
        for (item in contacts) {
            assertEquals(1, jdbc.queryForObject("select count(*) from professor_contacts where id = ? and deleted_at is not null", Int::class.java, item.id))
        }
        assertEquals(firstDeletion, jdbc.queryForObject("select deleted_at from professor_contacts where id = ?", java.sql.Timestamp::class.java, contact.id))
        mvc.perform(get("/api/v1/professors/$id")).andExpect(status().isNotFound)
        mvc.perform(get("/api/v1/professors/$id/contacts")).andExpect(status().isNotFound)
        mvc.perform(get(path).with(authentication(admin()))).andExpect(status().isNotFound)
    }

    @Test @Transactional fun `public pagination campus filter and contact projection do not load entities`() {
        val campus = "campus-${UUID.randomUUID()}"
        val first = create(campus)
        val second = create(campus)
        val outside = create("other-$campus")
        asAdmin { service.createContact(first.id, CreateProfessorContactRequest(ProfessorContactType.EMAIL, "first@example.com")) }
        val deleted = asAdmin { service.createContact(first.id, CreateProfessorContactRequest(ProfessorContactType.PHONE, "deleted")) }
        asAdmin { service.deleteContact(first.id, deleted.id, actorId) }
        em.flush()
        jdbc.update("update professors set created_at = '2020-01-01T00:00:00Z' where id = ?", first.id)
        jdbc.update("update professors set created_at = '2021-01-01T00:00:00Z' where id = ?", second.id)
        em.clear()
        val page = service.getProfessors(0, 1, campus)
        assertEquals(2L, page.totalElements)
        assertTrue(page.hasNext)
        assertEquals(first.id, page.content.single().id)
        assertEquals("first@example.com", page.content.single().contacts.single().contactValue)
        val next = service.getProfessors(1, 1, campus)
        assertEquals(second.id, next.content.single().id)
        assertTrue(!next.hasNext)
        assertTrue(next.content.none { it.id == outside.id })
        assertEquals(1, service.getContacts(first.id).size)
        assertEquals(first.id, service.getProfessor(first.id).id)
        assertEquals(0, em.unwrap(Session::class.java).statistics.entityCount)
        mvc.perform(get("/api/v1/professors").param("campus", campus)).andExpect(status().isOk)
        mvc.perform(get("/api/v1/professors/${first.id}/contacts")).andExpect(status().isOk)
        mvc.perform(get("/admin/professors").param("campus", campus).with(authentication(admin()))).andExpect(status().isOk)
    }

    @Test fun `validation preserves form and rejects blank oversized and invalid contact values`() {
        val invalid = mvc.perform(post("/admin/professors").with(authentication(admin())).with(csrf())
            .param("name", " ").param("campus", "보존 캠퍼스").param("labAddress", "보존 연구실"))
            .andExpect(status().isOk).andReturn().response.contentAsString
        assertTrue(invalid.contains("이름을 입력해주세요"))
        assertTrue(invalid.contains("보존 캠퍼스"))
        for (field in listOf("name", "campus", "labAddress")) {
            mvc.perform(post("/admin/professors").with(authentication(admin())).with(csrf())
                .param("name", if (field == "name") "가".repeat(256) else "교수")
                .param("campus", if (field == "campus") "가".repeat(256) else "캠퍼스")
                .param("labAddress", if (field == "labAddress") "가".repeat(256) else "연구실"))
                .andExpect(status().isOk)
        }
        val professor = create()
        for ((type, value) in listOf("OTHER" to "value", "EMAIL" to " ", "PHONE" to "가".repeat(256))) {
            assertNotNull(mutate("/admin/professors/${professor.id}/contacts", "contactType" to type, "contactValue" to value).flashMap["error"])
        }
        assertTrue(service.getContacts(professor.id).isEmpty())
        val maximum = "가".repeat(255)
        val valid = asAdmin { service.create(CreateProfessorRequest(maximum, maximum, maximum, primaryMajor = "Design")) }
        asAdmin { service.createContact(valid.id, CreateProfessorContactRequest(ProfessorContactType.INSTAGRAM, maximum)) }
        for ((field, value) in listOf("page" to "-1", "page" to "abc", "size" to "0", "size" to "101")) {
            mvc.perform(get("/api/v1/professors").param(field, value)).andExpect(status().isBadRequest)
        }
        mvc.perform(get("/api/v1/professors/not-a-uuid")).andExpect(status().isBadRequest)
    }

    @Test fun `only admin with CSRF can mutate and contacts cannot be edited across professors`() {
        val first = create()
        val second = create()
        val contact = asAdmin { service.createContact(first.id, CreateProfessorContactRequest(ProfessorContactType.EMAIL, "original@example.com")) }
        assertFailsWith<BusinessException> {
            asAdmin { service.updateContact(second.id, contact.id, UpdateProfessorContactRequest(ProfessorContactType.PHONE, "changed")) }
        }
        assertEquals("original@example.com", service.getContacts(first.id).single().contactValue)
        mvc.perform(get("/admin/professors").with(anonymous())).andExpect(status().is3xxRedirection)
        mvc.perform(post("/admin/professors").with(anonymous()).with(csrf())).andExpect(status().is3xxRedirection)
        mvc.perform(post("/admin/professors").with(user("viewer").roles("USER")).with(csrf())).andExpect(status().isForbidden)
        mvc.perform(post("/admin/professors").with(authentication(admin()))).andExpect(status().isForbidden)
        SecurityContextHolder.getContext().authentication = UsernamePasswordAuthenticationToken.authenticated(
            "viewer", null, listOf(SimpleGrantedAuthority("ROLE_USER"))
        )
        try {
            assertFailsWith<AccessDeniedException> { service.delete(first.id, actorId) }
        } finally { TestSecurityContextHolder.clearContext() }
        mvc.perform(post("/api/v1/professors")).andExpect(status().isMethodNotAllowed)
    }

    @Test fun `deleted professor permits recreation and rejects further child mutation`() {
        val professor = create()
        asAdmin { service.delete(professor.id, actorId) }
        val recreated = asAdmin { service.create(CreateProfessorRequest(professor.name, professor.campus, professor.labAddress, primaryMajor = "Design")) }
        assertNotEquals(professor.id, recreated.id)
        assertFailsWith<BusinessException> {
            asAdmin { service.createContact(professor.id, CreateProfessorContactRequest(ProfessorContactType.EMAIL, "blocked@example.com")) }
        }
        assertTrue(service.getProfessors(0, 100, professor.campus).content.none { it.id == professor.id })
        assertEquals(recreated.id, service.getProfessor(recreated.id).id)
    }

    @Test fun `concurrent professor deletion and contact creation cannot leave an active orphan`() {
        val professor = create()
        val ready = CountDownLatch(2)
        val start = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(2)
        try {
            val deletion = pool.submit {
                ready.countDown()
                check(start.await(10, TimeUnit.SECONDS))
                asAdmin { service.delete(professor.id, actorId) }
            }
            val creation = pool.submit {
                ready.countDown()
                check(start.await(10, TimeUnit.SECONDS))
                try {
                    asAdmin { service.createContact(professor.id, CreateProfessorContactRequest(ProfessorContactType.EMAIL, "race@example.com")) }
                } catch (exception: BusinessException) {
                    assertEquals(com.dc2026.exhibition.common.exception.CommonErrorCode.RESOURCE_NOT_FOUND, exception.errorCode)
                }
            }
            assertTrue(ready.await(10, TimeUnit.SECONDS))
            start.countDown()
            deletion.get(20, TimeUnit.SECONDS)
            creation.get(20, TimeUnit.SECONDS)
            assertEquals(0, jdbc.queryForObject("select count(*) from professor_contacts where professor_id = ? and deleted_at is null", Int::class.java, professor.id))
            assertFailsWith<BusinessException> { service.getProfessor(professor.id) }
        } finally {
            start.countDown()
            pool.shutdownNow()
        }
    }
}
