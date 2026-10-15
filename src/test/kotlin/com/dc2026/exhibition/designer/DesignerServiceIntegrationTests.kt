package com.dc2026.exhibition.designer

import com.dc2026.exhibition.auth.domain.model.UserRole
import com.dc2026.exhibition.common.entity.BaseEntity
import com.dc2026.exhibition.common.exception.BusinessException
import com.dc2026.exhibition.common.exception.CommonErrorCode
import com.dc2026.exhibition.common.model.AuthUser
import com.dc2026.exhibition.designer.application.service.DesignerService
import com.dc2026.exhibition.designer.domain.entity.Designer
import com.dc2026.exhibition.designer.domain.entity.DesignerContact
import com.dc2026.exhibition.designer.domain.entity.DesignerIcon
import com.dc2026.exhibition.designer.domain.exception.DesignerErrorCode
import com.dc2026.exhibition.designer.domain.model.DesignerContactType
import com.dc2026.exhibition.designer.domain.model.DesignerIconType
import com.dc2026.exhibition.designer.domain.model.DesignerMajorType
import com.dc2026.exhibition.designer.presentation.dto.*
import com.dc2026.exhibition.project.application.service.DesignerProjectDeletion
import com.dc2026.exhibition.project.domain.entity.Hashtag
import com.dc2026.exhibition.project.domain.entity.Project
import com.dc2026.exhibition.project.domain.entity.ProjectFile
import com.dc2026.exhibition.project.domain.entity.ProjectHashtag
import com.dc2026.exhibition.project.domain.model.ProjectFileType
import com.dc2026.exhibition.project.domain.model.ProjectType
import com.dc2026.exhibition.project.infrastructure.persistence.DesignerProjectDeletionImpl
import com.dc2026.exhibition.support.PostgreSqlTestConfiguration
import jakarta.persistence.EntityManager
import jakarta.persistence.PersistenceException
import jakarta.validation.Validator
import org.junit.jupiter.api.AfterEach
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
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.test.annotation.DirtiesContext
import org.springframework.test.context.ActiveProfiles
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.TransactionTemplate
import java.util.UUID
import java.sql.SQLException
import kotlin.test.*

@SpringBootTest
@ActiveProfiles("integration")
@Import(PostgreSqlTestConfiguration::class, DesignerServiceIntegrationTests.FailureConfiguration::class)
@Transactional
class DesignerServiceIntegrationTests {
    @Autowired private lateinit var service: DesignerService
    @Autowired private lateinit var em: EntityManager
    @Autowired private lateinit var validator: Validator
    @Autowired private lateinit var transactions: PlatformTransactionManager
    @Autowired private lateinit var deletion: FailingProjectDeletion
    private val actor = UUID.randomUUID()

    @BeforeEach
    fun authenticate() {
        deletion.fail = false
        SecurityContextHolder.getContext().authentication = UsernamePasswordAuthenticationToken(
            AuthUser(actor, UserRole.ADMIN), null, listOf(SimpleGrantedAuthority("ROLE_ADMIN"))
        )
    }

    @AfterEach
    fun clearAuthentication() {
        deletion.fail = false
        SecurityContextHolder.clearContext()
    }

    @Test
    fun `English name is required up to sixty four characters and returned by projection`() {
        for (value in listOf("", " ", "x".repeat(65))) {
            assertFailsWith<BusinessException> {
                service.createDesigner(CreateDesignerRequest("english-$value", "intro", DesignerMajorType.VISUAL, value))
            }
        }
        val created = service.createDesigner(CreateDesignerRequest("english", "intro", DesignerMajorType.VISUAL, "x".repeat(64)))
        em.clear()
        assertEquals("x".repeat(64), service.getDesigner(created.id).englishName)
        service.updateDesigner(created.id, UpdateDesignerRequest("english", "intro", DesignerMajorType.VISUAL, "Updated Name"))
        assertEquals("Updated Name", service.getDesigner(created.id).englishName)
    }

    @Test
    fun `description accepts three hundred characters and rejects overflow on create and update`() {
        val request = CreateDesignerRequest("description-limit", "가".repeat(300), DesignerMajorType.VISUAL, "English Name")
        assertTrue(validator.validate(request).isEmpty())
        val created = service.createDesigner(request)
        service.updateDesigner(created.id, UpdateDesignerRequest(request.name, request.description, request.majorType, request.englishName))
        assertEquals(request.description, service.getDesigner(created.id).description)
        val invalid = request.copy(description = "가".repeat(301))
        assertTrue(validator.validate(invalid).any { it.propertyPath.toString() == "description" })
        assertFailsWith<BusinessException> { service.createDesigner(invalid.copy(name = "overflow")) }
        val update = UpdateDesignerRequest(request.name, invalid.description, request.majorType, request.englishName)
        assertTrue(validator.validate(update).any { it.propertyPath.toString() == "description" })
        assertFailsWith<BusinessException> { service.updateDesigner(created.id, update) }
        assertEquals(request.description, service.getDesigner(created.id).description)
    }

    @Test
    fun `ETC contact URL is persisted projected updated and cleared`() {
        val designer = designer("links")
        val contact = service.createDesignerContact(designer.id!!,
            CreateDesignerContactRequest(DesignerContactType.ETC, "Portfolio", " https://example.com/work "))
        em.flush()
        em.clear()
        assertEquals("https://example.com/work", service.getDesigner(designer.id!!).contacts.single().url)
        service.updateDesignerContact(designer.id!!, contact.id,
            UpdateDesignerContactRequest(DesignerContactType.ETC, "Website", "https://example.com/new"))
        assertEquals("https://example.com/new", service.getDesignerContacts(designer.id!!).single().url)
        service.updateDesignerContact(designer.id!!, contact.id,
            UpdateDesignerContactRequest(DesignerContactType.ETC, "Website", " "))
        assertNull(service.getDesignerContacts(designer.id!!).single().url)
        assertFailsWith<BusinessException> {
            service.createDesignerContact(designer.id!!,
                CreateDesignerContactRequest(DesignerContactType.ETC, "Unsafe", "javascript:alert(1)"))
        }
    }

    @Test
    fun `create update and list return persisted audited data and children`() {
        val created = service.createDesigner(CreateDesignerRequest("홍길동", "소개", DesignerMajorType.VISUAL, "English Name"))
        assertNotNull(created.createdAt)
        assertEquals(actor, em.find(Designer::class.java, created.id).createdBy)
        val contact = service.createDesignerContact(created.id, CreateDesignerContactRequest(DesignerContactType.EMAIL, "old@example.com"))
        val icon = service.createDesignerIcon(created.id, CreateDesignerIconRequest("https://example.com/icon.png", DesignerIconType.BLACK))
        service.updateDesignerContact(created.id, contact.id, UpdateDesignerContactRequest(DesignerContactType.PHONE, "01012345678"))
        service.updateDesignerIcon(created.id, icon.id, UpdateDesignerIconRequest("https://example.com/hover.png", DesignerIconType.HOVERED))
        val updated = service.updateDesigner(created.id, UpdateDesignerRequest("수정", "새 소개", DesignerMajorType.INDUSTRIAL, "English Name"))
        assertEquals("수정", updated.name)
        assertEquals(DesignerContactType.PHONE, updated.contacts.single().type)
        assertEquals(DesignerIconType.HOVERED, updated.icons.single().type)
        val page = service.getDesigners(0, 1, DesignerMajorType.INDUSTRIAL)
        assertEquals(created.id, page.content.single().id)
        assertEquals(1L, page.totalElements)
        assertFalse(page.hasNext)
        assertTrue(service.getDesigners(0, 20, DesignerMajorType.VISUAL).content.isEmpty())
    }

    @Test
    fun `single designer includes only active contacts and icons`() {
        val designer = designer("detail")
        val contact = persist(DesignerContact(designer, DesignerContactType.EMAIL, "active@example.com"))
        val icon = persist(DesignerIcon(designer, "https://example.com/active.png", DesignerIconType.BLACK))
        val deletedContact = persist(DesignerContact(designer, DesignerContactType.PHONE, "deleted"))
        val deletedIcon = persist(DesignerIcon(designer, "https://example.com/deleted.png", DesignerIconType.HOVERED))
        deletedContact.delete(actor)
        deletedIcon.delete(actor)
        em.flush()
        em.clear()

        val response = service.getDesigner(designer.id!!)
        assertEquals(designer.id, response.id)
        assertEquals("detail", response.name)
        assertEquals(listOf(contact.id), response.contacts.map { it.id })
        assertEquals(listOf(icon.id), response.icons.map { it.id })
    }

    @Test
    fun `single designer rejects missing and deleted designers`() {
        assertEquals(CommonErrorCode.RESOURCE_NOT_FOUND, assertFailsWith<BusinessException> {
            service.getDesigner(UUID.randomUUID())
        }.errorCode)
        val designer = designer("deleted detail")
        designer.delete(actor)
        em.flush()
        em.clear()
        assertEquals(CommonErrorCode.RESOURCE_NOT_FOUND, assertFailsWith<BusinessException> {
            service.getDesigner(designer.id!!)
        }.errorCode)
    }

    @Test
    fun `child mutations reject ids belonging to another designer`() {
        val first = designer("first")
        val second = designer("second")
        val contact = persist(DesignerContact(second, DesignerContactType.EMAIL, "other@example.com"))
        val icon = persist(DesignerIcon(second, "https://example.com/other.png", DesignerIconType.BLACK))
        val error = assertFailsWith<BusinessException> {
            service.updateDesignerContact(first.id!!, contact.id!!, UpdateDesignerContactRequest(DesignerContactType.PHONE, "changed"))
        }
        assertEquals(CommonErrorCode.RESOURCE_NOT_FOUND, error.errorCode)
        assertEquals(CommonErrorCode.RESOURCE_NOT_FOUND, assertFailsWith<BusinessException> {
            service.deleteDesignerIcon(first.id!!, icon.id!!, actor)
        }.errorCode)
        assertEquals("other@example.com", contact.content)
        assertNull(icon.deletedAt)
    }

    @Test
    fun `individual child deletion leaves parent active and hides child`() {
        val designer = designer("parent")
        val contact = persist(DesignerContact(designer, DesignerContactType.EMAIL, "test@example.com"))
        val icon = persist(DesignerIcon(designer, "https://example.com/icon.png", DesignerIconType.BLACK))
        service.deleteDesignerContact(designer.id!!, contact.id!!, actor)
        service.deleteDesignerIcon(designer.id!!, icon.id!!, actor)
        assertTrue(service.getDesignerContacts(designer.id!!).isEmpty())
        assertTrue(service.getDesignerIcons(designer.id!!).isEmpty())
        assertNull(designer.deletedAt)
        assertEquals(actor, contact.deletedBy)
        assertEquals(actor, icon.deletedBy)
    }

    @Test
    fun `parent deletion soft deletes owned graph but preserves shared hashtag and other designer`() {
        val fixture = graph()
        val other = designer("other")
        val otherProject = persist(Project(other, "other project", ProjectType.VISUAL, "body"))
        val otherLink = persist(ProjectHashtag(otherProject, fixture.hashtag))
        val previousActor = UUID.randomUUID()
        val oldContact = persist(DesignerContact(fixture.designer, DesignerContactType.PHONE, "old"))
        oldContact.delete(previousActor)
        em.flush()
        em.refresh(oldContact)
        val oldDeletedAt = oldContact.deletedAt
        val oldContactId = oldContact.id!!
        service.deleteDesigner(fixture.designer.id!!, actor)
        em.flush()
        em.clear()
        for (entity in fixture.owned) {
            val stored = em.find(entity.javaClass, entity.id!!)
            assertNotNull(stored.deletedAt)
            assertEquals(actor, stored.deletedBy)
        }
        assertNull(em.find(Hashtag::class.java, fixture.hashtag.id).deletedAt)
        assertNull(em.find(ProjectHashtag::class.java, otherLink.id).deletedAt)
        assertNull(em.find(Designer::class.java, other.id).deletedAt)
        assertEquals(previousActor, em.find(DesignerContact::class.java, oldContactId).deletedBy)
        assertEquals(oldDeletedAt, em.find(DesignerContact::class.java, oldContactId).deletedAt)
        assertFalse(service.getDesigners(0, 20, null).content.any { it.id == fixture.designer.id })
        assertEquals(CommonErrorCode.RESOURCE_NOT_FOUND, assertFailsWith<BusinessException> {
            service.getDesignerContacts(fixture.designer.id!!)
        }.errorCode)
    }

    @Test
    fun `deleted designer cannot be edited or receive new children`() {
        val designer = designer("deleted")
        designer.delete(actor)
        em.flush()
        assertEquals(CommonErrorCode.RESOURCE_NOT_FOUND, assertFailsWith<BusinessException> {
            service.createDesignerContact(designer.id!!, CreateDesignerContactRequest(DesignerContactType.EMAIL, "a@example.com"))
        }.errorCode)
        assertEquals(CommonErrorCode.RESOURCE_NOT_FOUND, assertFailsWith<BusinessException> {
            service.updateDesigner(designer.id!!, UpdateDesignerRequest("new", "new", DesignerMajorType.VISUAL, "English Name"))
        }.errorCode)
    }

    @Test
    fun `duplicate active name and major is rejected`() {
        designer("duplicate")
        assertEquals(DesignerErrorCode.DUPLICATE_DESIGNER, assertFailsWith<BusinessException> {
            service.createDesigner(CreateDesignerRequest("duplicate", "intro", DesignerMajorType.VISUAL, "English Name"))
        }.errorCode)
    }

    @Test
    fun `soft deleted designer name and major can be recreated while retaining deleted rows`() {
        val original = designer("recreated")
        service.deleteDesigner(original.id!!, actor)
        val replacement = service.createDesigner(CreateDesignerRequest("recreated", "intro", DesignerMajorType.VISUAL, "English Name"))
        assertNotEquals(original.id, replacement.id)
        service.deleteDesigner(replacement.id, actor)
        val latest = service.createDesigner(CreateDesignerRequest("recreated", "latest", DesignerMajorType.VISUAL, "English Name"))
        em.clear()
        assertNotNull(em.find(Designer::class.java, original.id).deletedAt)
        assertNotNull(em.find(Designer::class.java, replacement.id).deletedAt)
        assertNull(em.find(Designer::class.java, latest.id).deletedAt)
        assertEquals(latest.id, service.getDesigners(0, 100, null).content.single { it.name == "recreated" }.id)
    }

    @Test
    fun `designer update can reuse deleted name and keep its own active name`() {
        val deleted = designer("renamed")
        service.deleteDesigner(deleted.id!!, actor)
        val active = designer("other name")
        val request = UpdateDesignerRequest("renamed", "updated", DesignerMajorType.VISUAL, "English Name")
        assertEquals("renamed", service.updateDesigner(active.id!!, request).name)
        assertEquals("renamed", service.updateDesigner(active.id!!, request).name)
    }

    @Test
    fun `Flyway foreign key rejects a contact without an existing designer`() {
        val error = assertFailsWith<PersistenceException> {
            em.createNativeQuery(
                "insert into designer_contacts (id, designer_id, type, content) values (:id, :designerId, 'EMAIL', 'test@example.com')"
            ).setParameter("id", UUID.randomUUID())
                .setParameter("designerId", UUID.randomUUID()).executeUpdate()
        }
        assertEquals("23503", sqlState(error))
    }

    @Test
    fun `Flyway unique constraint rejects duplicate name and major at database level`() {
        designer("database duplicate")
        val error = assertFailsWith<PersistenceException> {
            em.createNativeQuery(
                "insert into designers (id, name, description, major_type) values (:id, 'database duplicate', 'intro', 'VISUAL')"
            ).setParameter("id", UUID.randomUUID()).executeUpdate()
        }
        assertEquals("23505", sqlState(error))
    }

    private fun sqlState(error: Throwable) =
        generateSequence(error) { it.cause }.filterIsInstance<SQLException>().first().sqlState

    @Test
    fun `pagination and field validation reject invalid inputs`() {
        for ((page, size) in listOf(-1 to 20, 0 to 0, 0 to 101)) {
            assertEquals(CommonErrorCode.BAD_REQUEST, assertFailsWith<BusinessException> {
                service.getDesigners(page, size, null)
            }.errorCode)
        }
        val fields = validator.validate(CreateDesignerRequest(" ", "", DesignerMajorType.VISUAL, "English Name"))
            .map { it.propertyPath.toString() }.toSet()
        assertEquals(setOf("name", "description"), fields)
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @DirtiesContext(methodMode = DirtiesContext.MethodMode.AFTER_METHOD)
    fun `cascade failure rolls back both JPA and bulk SQL deletions`() {
        val tx = TransactionTemplate(transactions)
        val fixture = tx.execute { graph() }
        deletion.fail = true
        assertFailsWith<IllegalStateException> { service.deleteDesigner(fixture.designer.id!!, actor) }
        tx.execute {
            for (entity in fixture.owned) assertNull(em.find(entity.javaClass, entity.id!!).deletedAt)
        }
    }

    private fun designer(name: String) = persist(Designer(name, "intro", DesignerMajorType.VISUAL, "English Name"))
    private fun <T : BaseEntity> persist(entity: T): T {
        em.persist(entity)
        em.flush()
        return entity
    }

    private fun graph(): Graph {
        val designer = designer("graph")
        val contact = persist(DesignerContact(designer, DesignerContactType.EMAIL, "test@example.com"))
        val icon = persist(DesignerIcon(designer, "https://example.com/icon.png", DesignerIconType.BLACK))
        val project = persist(Project(designer, "project", ProjectType.VISUAL, "body"))
        val file = persist(ProjectFile(project, ProjectFileType.IMAGE, 0, "https://example.com/file.png"))
        val hashtag = persist(Hashtag("shared"))
        val link = persist(ProjectHashtag(project, hashtag))
        return Graph(designer, hashtag, listOf(designer, contact, icon, project, file, link))
    }

    private data class Graph(val designer: Designer, val hashtag: Hashtag, val owned: List<BaseEntity>)

    class FailingProjectDeletion(private val delegate: DesignerProjectDeletion) : DesignerProjectDeletion {
        var fail = false
        override fun deleteByDesigner(designerId: UUID, deletedBy: UUID) {
            delegate.deleteByDesigner(designerId, deletedBy)
            if (fail) error("simulated cascade failure")
        }
    }

    @TestConfiguration
    class FailureConfiguration {
        @Bean
        @Primary
        fun failingProjectDeletion(delegate: DesignerProjectDeletionImpl) = FailingProjectDeletion(delegate)
    }
}
