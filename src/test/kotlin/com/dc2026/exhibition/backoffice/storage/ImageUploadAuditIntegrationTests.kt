package com.dc2026.exhibition.backoffice.storage

import com.dc2026.exhibition.auth.domain.model.UserRole
import com.dc2026.exhibition.backoffice.application.repository.ImageUploadAuditRepository
import com.dc2026.exhibition.backoffice.application.service.ImageUploadService
import com.dc2026.exhibition.backoffice.domain.entity.ImageUploadAudit
import com.dc2026.exhibition.backoffice.infrastructure.persistence.repository.ImageUploadAuditRepositoryImpl
import com.dc2026.exhibition.common.model.AuthUser
import com.dc2026.exhibition.support.PostgreSqlTestConfiguration
import com.dc2026.exhibition.support.persistSessionAdmin
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.context.annotation.Primary
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.test.context.TestSecurityContextHolder
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager
import org.springframework.transaction.support.TransactionTemplate
import org.springframework.web.context.WebApplicationContext
import software.amazon.awssdk.services.s3.S3Client
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID
import javax.imageio.ImageIO
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@SpringBootTest
@ActiveProfiles("integration")
@Import(PostgreSqlTestConfiguration::class, ImageUploadAuditIntegrationTests.FailureConfiguration::class)
class ImageUploadAuditIntegrationTests {
    @MockitoBean
    private lateinit var s3Client: S3Client

    @Autowired
    private lateinit var uploads: ImageUploadService
    @Autowired
    private lateinit var jdbc: JdbcTemplate
    @Autowired
    private lateinit var failing: FailingAuditRepository
    @Autowired
    private lateinit var transactions: PlatformTransactionManager
    @Autowired
    private lateinit var context: WebApplicationContext
    private lateinit var mvc: MockMvc
    private val actorId = UUID.randomUUID()
    private val actor
        get() = UsernamePasswordAuthenticationToken.authenticated(
            AuthUser(actorId, UserRole.ADMIN), null, listOf(SimpleGrantedAuthority("ROLE_ADMIN"))
        )
    private val bytes
        get() = ByteArrayOutputStream().also {
            ImageIO.write(BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", it)
        }.toByteArray()

    companion object {
        private val directory: Path = Files.createTempDirectory("image-audit-tests-")
        @JvmStatic
        @DynamicPropertySource
        fun storage(registry: DynamicPropertyRegistry) {
            registry.add("storage.local.directory") { directory.toString() }
        }
    }

    @BeforeEach
    fun setup() {
        failing.failAtCommit = false
        TestSecurityContextHolder.clearContext()
        persistSessionAdmin(context, actorId)
        TestSecurityContextHolder.setAuthentication(actor)
        mvc = MockMvcBuilders.webAppContextSetup(context).apply<DefaultMockMvcBuilder>(springSecurity()).build()
    }

    @AfterEach
    fun cleanup() {
        failing.failAtCommit = false
        TestSecurityContextHolder.clearContext()
        Files.list(directory).use { files -> files.forEach { Files.deleteIfExists(it) } }
    }

    @Test
    fun `successful upload commits URL actual format size and User audit fields`() {
        val data = bytes
        val stored = uploads.upload(data)
        val row = jdbc.queryForMap("select * from uploaded_files where url = ?", stored)
        assertEquals(data.size.toLong(), (row["size_bytes"] as Number).toLong())
        assertEquals("image/png", row["content_type"])
        assertEquals(actorId, row["created_by"])
        assertEquals(actorId, row["updated_by"])
        assertNotNull(row["created_at"])
        assertNull(row["deleted_at"])
        assertContentEquals(data, Files.readAllBytes(directory.resolve(stored.substringAfterLast('/'))))
    }

    @Test
    fun `commit failure returns generic HTTP failure rolls back audit and compensates file`() {
        failing.failAtCommit = true
        val response = mvc.perform(
            multipart("/admin/uploads/images")
                .file(org.springframework.mock.web.MockMultipartFile("file", "untrusted.svg", "image/svg+xml", bytes))
                .with(authentication(actor)).with(csrf())
        ).andExpect(status().isInternalServerError).andReturn().response
        assertTrue(response.contentAsString.contains("이미지 업로드에 실패했습니다"))
        assertFalse(response.contentAsString.contains("simulated commit failure"))
        assertEquals(
            0,
            jdbc.queryForObject("select count(*) from uploaded_files where created_by = ?", Int::class.java, actorId)
        )
        Files.list(directory).use { assertFalse(it.findAny().isPresent) }
    }

    @Test
    fun `audit is committed independently before upload returns even inside another transaction`() {
        var stored: String? = null
        assertFailsWith<IllegalStateException> {
            TransactionTemplate(transactions).executeWithoutResult {
                stored = uploads.upload(bytes)
                throw IllegalStateException("outer rollback")
            }
        }
        assertEquals(
            1,
            jdbc.queryForObject("select count(*) from uploaded_files where url = ?", Int::class.java, stored!!)
        )
        assertTrue(Files.exists(directory.resolve(stored!!.substringAfterLast('/'))))
    }

    @TestConfiguration
    class FailureConfiguration {
        @Bean
        @Primary
        fun failingAuditRepository(actual: ImageUploadAuditRepositoryImpl) = FailingAuditRepository(actual)
    }

    class FailingAuditRepository(private val actual: ImageUploadAuditRepositoryImpl) : ImageUploadAuditRepository {
        @Volatile
        var failAtCommit = false
        override fun save(audit: ImageUploadAudit) {
            actual.save(audit)
            if (failAtCommit) TransactionSynchronizationManager.registerSynchronization(object :
                TransactionSynchronization {
                override fun beforeCommit(readOnly: Boolean) {
                    throw IllegalStateException("simulated commit failure")
                }
            })
        }
    }
}
