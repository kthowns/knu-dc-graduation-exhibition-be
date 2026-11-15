package com.dc2026.exhibition.commonimage

import com.dc2026.exhibition.auth.domain.model.UserRole
import com.dc2026.exhibition.common.exception.BusinessException
import com.dc2026.exhibition.common.model.AuthUser
import com.dc2026.exhibition.commonimage.application.service.CommonImageService
import com.dc2026.exhibition.commonimage.domain.model.CommonImageType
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
import org.springframework.transaction.annotation.Propagation
import org.springframework.web.context.WebApplicationContext
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import com.dc2026.exhibition.commonimage.application.repository.CommonImageRepository
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import kotlin.test.*

@SpringBootTest
@ActiveProfiles("integration")
@Import(PostgreSqlTestConfiguration::class)
@Transactional
class CommonImageIntegrationTests {
    @Autowired private lateinit var service: CommonImageService
    @Autowired private lateinit var context: WebApplicationContext
    @Autowired private lateinit var em: EntityManager
    @Autowired private lateinit var jdbc: JdbcTemplate
    @Autowired private lateinit var repository: CommonImageRepository
    @Autowired private lateinit var transactionManager: PlatformTransactionManager
    private lateinit var mvc: MockMvc
    private val actorId = UUID.randomUUID()
    private val making = CommonImageType.MAKING_PROCESS
    private val view = CommonImageType.EXHIBITION_VIEW
    private fun admin() = UsernamePasswordAuthenticationToken.authenticated(
        AuthUser(actorId, UserRole.ADMIN), null, listOf(SimpleGrantedAuthority("ROLE_ADMIN")))

    @BeforeEach fun setup() {
        com.dc2026.exhibition.support.persistSessionAdmin(context, actorId)
        jdbc.update("delete from common_images")
        TestSecurityContextHolder.setAuthentication(admin())
        mvc = MockMvcBuilders.webAppContextSetup(context).apply<DefaultMockMvcBuilder>(springSecurity()).build()
    }
    @AfterEach fun clear() = TestSecurityContextHolder.clearContext()
    private fun create(name: String, type: CommonImageType = making) = service.create(name, "/api/images/test.png", type)

    @Test fun `public pages project DTOs without loading entities and isolate types`() {
        create("첫 이미지")
        create("두번째 이미지")
        create("전경", view)
        em.clear()
        val session = em.unwrap(Session::class.java)
        assertEquals(0, session.statistics.entityCount)
        val page = service.list(making, 0, 1)
        assertEquals("첫 이미지", page.content.single().name)
        assertEquals(2L, page.totalElements)
        assertTrue(page.hasNext)
        assertEquals("두번째 이미지", service.list(making, 1, 1).content.single().name)
        assertEquals(0, session.statistics.entityCount)
        TestSecurityContextHolder.clearContext()
        mvc.perform(get("/api/v1/common-images/making-process").param("size", "1"))
            .andExpect(status().isOk).andExpect(jsonPath("$.data.totalElements").value(2))
        mvc.perform(get("/api/v1/common-images/exhibition-view"))
            .andExpect(status().isOk).andExpect(jsonPath("$.data.content[0].name").value("전경"))
        for (params in listOf("page" to "-1", "size" to "0", "size" to "101")) {
            mvc.perform(get("/api/v1/common-images/making-process").param(params.first, params.second))
                .andExpect(status().isBadRequest)
        }
    }

    @Test fun `ordering swaps safely type changes append and deletion excludes images`() {
        val first = create("첫 이미지")
        val second = create("두번째 이미지")
        create("전경", view)
        service.move(second, "up")
        assertEquals(listOf(second, first), service.list(making, 0, 20).content.map { it.id })
        service.move(second, "down")
        assertEquals(listOf(first, second), service.list(making, 0, 20).content.map { it.id })
        service.update(second, "변경", "/api/images/new.png", view)
        assertEquals(2, service.get(second).priority)
        service.delete(second, actorId)
        em.flush()
        val replacement = create("새 전경", view)
        assertEquals(2, service.get(replacement).priority)
        assertEquals(1, service.list(making, 0, 20).content.size)
        assertFailsWith<BusinessException> { service.get(second) }
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    fun `concurrent additions into an empty type receive distinct increasing priorities`() {
        val workers = Executors.newFixedThreadPool(8)
        val start = CountDownLatch(1)
        try {
            val results = (1..8).map { index -> workers.submit<UUID> {
                TestSecurityContextHolder.setAuthentication(admin())
                try {
                    check(start.await(10, TimeUnit.SECONDS))
                    create("동시 등록 $index")
                } finally { TestSecurityContextHolder.clearContext() }
            } }
            start.countDown()
            val ids = results.map { it.get(30, TimeUnit.SECONDS) }
            assertEquals(8, ids.toSet().size)
            val page = service.list(making, 0, 20)
            assertEquals((1..8).toList(), page.content.map { it.priority })
            assertEquals(8L, page.totalElements)
        } finally {
            workers.shutdownNow()
            workers.awaitTermination(10, TimeUnit.SECONDS)
            jdbc.update("delete from common_images where created_by = ?", actorId)
        }
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    fun `same type waits while another type can register and rollback releases the lock`() {
        val workers = Executors.newFixedThreadPool(2)
        val started = CountDownLatch(1)
        try {
            TransactionTemplate(transactionManager).executeWithoutResult { transaction ->
                repository.lockTypes(listOf(making))
                val waiting = workers.submit<UUID> {
                    TestSecurityContextHolder.setAuthentication(admin())
                    try {
                        started.countDown()
                        create("대기 이미지")
                    } finally { TestSecurityContextHolder.clearContext() }
                }
                assertTrue(started.await(5, TimeUnit.SECONDS))
                val independent = workers.submit<UUID> {
                    TestSecurityContextHolder.setAuthentication(admin())
                    try { create("독립 전경", view) } finally { TestSecurityContextHolder.clearContext() }
                }
                assertNotNull(independent.get(3, TimeUnit.SECONDS))
                assertFailsWith<TimeoutException> { waiting.get(250, TimeUnit.MILLISECONDS) }
                transaction.setRollbackOnly()
                // 대기 작업의 완료 확인은 트랜잭션 종료 이후 수행한다.
            }
            workers.shutdown()
            assertTrue(workers.awaitTermination(10, TimeUnit.SECONDS))
            assertEquals(1, service.list(making, 0, 20).content.size)
            assertEquals(1, service.list(view, 0, 20).content.size)
        } finally {
            workers.shutdownNow()
            workers.awaitTermination(10, TimeUnit.SECONDS)
            jdbc.update("delete from common_images where created_by = ?", actorId)
        }
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    fun `lock timeout returns a conflict page without inserting an image`() {
        val worker = Executors.newSingleThreadExecutor()
        try {
            TransactionTemplate(transactionManager).executeWithoutResult {
                repository.lockTypes(listOf(making))
                val request = worker.submit {
                    mvc.perform(post("/admin/common-images").with(authentication(admin())).with(csrf())
                        .param("name", "대기 시간 초과").param("url", "/api/images/test.png").param("type", making.name))
                        .andExpect(status().isConflict)
                        .andExpect(content().string(org.hamcrest.Matchers.containsString("다른 변경이 진행 중입니다")))
                }
                request.get(10, TimeUnit.SECONDS)
            }
            assertTrue(service.list(making, 0, 20).content.isEmpty())
        } finally {
            worker.shutdownNow()
            worker.awaitTermination(10, TimeUnit.SECONDS)
        }
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    fun `overlapping moves serialize and opposite type changes acquire locks in the same order`() {
        val workers = Executors.newFixedThreadPool(2)
        fun concurrent(first: () -> Unit, second: () -> Unit) {
            val start = CountDownLatch(1)
            val tasks = listOf(first, second).map { action -> workers.submit {
                TestSecurityContextHolder.setAuthentication(admin())
                try {
                    check(start.await(5, TimeUnit.SECONDS))
                    action()
                } finally { TestSecurityContextHolder.clearContext() }
            } }
            start.countDown()
            tasks.forEach { it.get(10, TimeUnit.SECONDS) }
        }
        try {
            val first = create("첫 이미지")
            val second = create("두번째 이미지")
            val third = create("세번째 이미지")
            concurrent({ service.move(third, "up") }, { service.move(third, "up") })
            assertEquals(listOf(third, first, second), service.list(making, 0, 20).content.map { it.id })
            val other = create("전경", view)
            concurrent(
                { service.update(first, "이동한 전경", "/api/images/test.png", view) },
                { service.update(other, "이동한 제작과정", "/api/images/test.png", making) }
            )
            assertEquals(view, service.get(first).type)
            assertEquals(making, service.get(other).type)
            for (type in listOf(making, view)) {
                val priorities = service.list(type, 0, 20).content.map { it.priority }
                assertEquals(priorities.size, priorities.toSet().size)
                assertTrue(priorities.all { it > 0 })
            }
        } finally {
            workers.shutdownNow()
            workers.awaitTermination(10, TimeUnit.SECONDS)
            jdbc.update("delete from common_images where created_by = ?", actorId)
        }
    }

    @Test fun `backoffice renders and supports create edit move and soft delete`() {
        mvc.perform(get("/admin/common-images").with(authentication(admin())))
            .andExpect(status().isOk).andExpect(content().string(org.hamcrest.Matchers.containsString("공용 이미지")))
        mvc.perform(get("/admin/common-images/new").with(authentication(admin())))
            .andExpect(status().isOk)
        mvc.perform(post("/admin/common-images").with(authentication(admin())).with(csrf())
            .param("name", "등록 이미지").param("url", "/api/images/new.png").param("type", making.name))
            .andExpect(status().is3xxRedirection)
        val image = service.list(making, 0, 20).content.single()
        mvc.perform(get("/admin/common-images/${image.id}").with(authentication(admin())))
            .andExpect(status().isOk)
        mvc.perform(post("/admin/common-images/${image.id}").with(authentication(admin())).with(csrf())
            .param("name", "수정 이미지").param("url", "/api/images/new.png").param("type", view.name))
            .andExpect(status().is3xxRedirection)
        assertEquals(view, service.get(image.id).type)
        mvc.perform(post("/admin/common-images/${image.id}/move").with(authentication(admin())).with(csrf()).param("direction", "up"))
            .andExpect(status().is3xxRedirection)
        mvc.perform(post("/admin/common-images/${image.id}/delete").with(authentication(admin())).with(csrf()))
            .andExpect(status().is3xxRedirection)
        assertTrue(service.list(view, 0, 20).content.isEmpty())
        mvc.perform(get("/admin/common-images").with(user("designer").roles("DESIGNER")))
            .andExpect(status().isForbidden)
    }
}
