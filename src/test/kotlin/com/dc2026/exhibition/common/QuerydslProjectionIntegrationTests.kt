package com.dc2026.exhibition.common

import com.dc2026.exhibition.auth.application.repository.AdminUserRepository
import com.dc2026.exhibition.auth.domain.entity.User
import com.dc2026.exhibition.auth.domain.model.UserRole
import com.dc2026.exhibition.committee.application.service.CommitteeService
import com.dc2026.exhibition.committee.domain.model.CommitteeMemberType
import com.dc2026.exhibition.committee.entity.Committee
import com.dc2026.exhibition.committee.entity.CommitteeTeam
import com.dc2026.exhibition.common.model.AuthUser
import com.dc2026.exhibition.designer.application.service.DesignerService
import com.dc2026.exhibition.designer.domain.entity.Designer
import com.dc2026.exhibition.designer.domain.entity.DesignerContact
import com.dc2026.exhibition.designer.domain.entity.DesignerIcon
import com.dc2026.exhibition.designer.domain.model.*
import com.dc2026.exhibition.guestbook.application.repository.GuestbookRepository
import com.dc2026.exhibition.guestbook.domain.entity.Guestbook
import com.dc2026.exhibition.support.PostgreSqlTestConfiguration
import jakarta.persistence.EntityManager
import org.hibernate.Session
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.test.context.TestSecurityContextHolder
import org.springframework.test.context.ActiveProfiles
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID
import kotlin.test.*

@SpringBootTest
@ActiveProfiles("integration")
@Import(PostgreSqlTestConfiguration::class)
@Transactional
class QuerydslProjectionIntegrationTests {
    @Autowired private lateinit var em: EntityManager
    @Autowired private lateinit var designers: DesignerService
    @Autowired private lateinit var committee: CommitteeService
    @Autowired private lateinit var guestbooks: GuestbookRepository
    @Autowired private lateinit var users: AdminUserRepository
    private val actor = UUID.randomUUID()

    @BeforeEach fun authenticate() {
        TestSecurityContextHolder.clearContext()
        SecurityContextHolder.getContext().authentication = UsernamePasswordAuthenticationToken.authenticated(
            AuthUser(actor, UserRole.ADMIN), null, listOf(SimpleGrantedAuthority("ROLE_ADMIN"))
        )
    }
    @AfterEach fun clearAuthentication() = TestSecurityContextHolder.clearContext()

    @Test fun `designer public reads project children without loading managed entities`() {
        val designer = Designer(UUID.randomUUID().toString(), "description", DesignerMajorType.INDUSTRIAL, "English Name")
        em.persist(designer)
        em.persist(DesignerContact(designer, DesignerContactType.EMAIL, "projection@example.com"))
        em.persist(DesignerIcon(designer, "/api/images/test.png", DesignerIconType.BLACK))
        em.flush()
        val id = requireNotNull(designer.id)
        em.clear()
        val detail = designers.getDesigner(id)
        assertEquals(designer.name, detail.name)
        assertEquals("projection@example.com", detail.contacts.single().content)
        assertEquals("/api/images/test.png", detail.icons.single().url)
        assertEquals(1, designers.getDesignerContacts(id).size)
        assertEquals(1, designers.getDesignerIcons(id).size)
        assertTrue(designers.getDesigners(0, 100, DesignerMajorType.INDUSTRIAL).content.any { it.id == id })
        assertEquals(0, em.unwrap(Session::class.java).statistics.entityCount)
    }

    @Test fun `committee reads combine team and ordered member projections without loading entities`() {
        val team = CommitteeTeam(UUID.randomUUID().toString().replace("-", ""))
        em.persist(team)
        em.persist(Committee(team, "member", CommitteeMemberType.MEMBER))
        em.persist(Committee(team, "leader", CommitteeMemberType.LEADER))
        em.flush()
        val id = requireNotNull(team.id)
        em.clear()
        assertEquals(listOf("leader", "member"), committee.getTeam(id).members.map { it.name })
        assertEquals(listOf("leader", "member"), committee.getMembers(id).map { it.name })
        assertEquals(2, committee.getTeams().single { it.id == id }.members.size)
        assertEquals(0, em.unwrap(Session::class.java).statistics.entityCount)
    }

    @Test fun `designer summaries page designers with all active icons and retain empty icon lists`() {
        val existingCount = requireNotNull(designers.getDesignerSummaries(0, 1, DesignerMajorType.INDUSTRIAL).totalElements)
        val first = Designer("summary-first", "private description", DesignerMajorType.INDUSTRIAL, "First English")
        val second = Designer("summary-second", "description", DesignerMajorType.INDUSTRIAL, "Second English")
        val deleted = Designer("summary-deleted", "description", DesignerMajorType.INDUSTRIAL, "Deleted").apply { delete(actor) }
        val otherMajor = Designer("summary-visual", "description", DesignerMajorType.VISUAL, "Visual")
        listOf(first, second, deleted, otherMajor).forEach(em::persist)
        val black = DesignerIcon(first, "/api/images/black.png", DesignerIconType.BLACK)
        val hovered = DesignerIcon(first, "/api/images/hovered.png", DesignerIconType.HOVERED)
        val deletedIcon = DesignerIcon(second, "/api/images/deleted.png", DesignerIconType.BLACK).apply { delete(actor) }
        listOf(black, hovered, deletedIcon).forEach(em::persist)
        em.persist(DesignerContact(first, DesignerContactType.EMAIL, "private@example.com"))
        em.flush()
        // Fix ordering explicitly so the pagination assertions do not depend on clock resolution.
        em.createNativeQuery("UPDATE designers SET created_at = :time WHERE id = :id")
            .setParameter("time", Instant.parse("2000-01-01T00:00:00Z")).setParameter("id", first.id).executeUpdate()
        em.createNativeQuery("UPDATE designers SET created_at = :time WHERE id = :id")
            .setParameter("time", Instant.parse("2000-01-02T00:00:00Z")).setParameter("id", second.id).executeUpdate()
        em.clear()

        val page = designers.getDesignerSummaries(0, 1, DesignerMajorType.INDUSTRIAL)
        val summary = page.content.single()
        assertEquals(first.id, summary.id)
        assertEquals(first.name, summary.name)
        assertEquals("First English", summary.englishName)
        assertEquals(DesignerMajorType.INDUSTRIAL, summary.majorType)
        assertEquals(setOf(black.id, hovered.id), summary.icons.map { it.id }.toSet())
        assertEquals(existingCount + 2, page.totalElements)
        assertTrue(page.hasNext)
        val next = designers.getDesignerSummaries(1, 1, DesignerMajorType.INDUSTRIAL)
        assertEquals(second.id, next.content.single().id)
        assertTrue(next.content.single().icons.isEmpty())
        assertEquals(existingCount > 0, next.hasNext)
        assertTrue(designers.getDesignerSummaries((existingCount + 2).toInt(), 1, DesignerMajorType.INDUSTRIAL).content.isEmpty())
        assertEquals(0, em.unwrap(Session::class.java).statistics.entityCount)

        // Backoffice still receives its full response, including contact counts.
        val admin = designers.getDesigners(0, 1, DesignerMajorType.INDUSTRIAL).content.single()
        assertEquals(first.id, admin.id)
        assertEquals("private description", admin.description)
        assertEquals("private@example.com", admin.contacts.single().content)
    }

    @Test fun `guestbook public and admin projections preserve counts and deleted visibility`() {
        val active = Guestbook("active", "public")
        val deleted = Guestbook("deleted", "admin only").apply { delete(actor) }
        em.persist(active)
        em.persist(deleted)
        em.flush()
        em.clear()
        val page = PageRequest.of(0, 100, Sort.by(Sort.Direction.DESC, "createdAt", "id"))
        val public = guestbooks.findActive(page)
        val admin = guestbooks.findAll(page)
        assertTrue(public.content.any { it.id == active.id })
        assertTrue(public.content.none { it.id == deleted.id })
        assertNotNull(admin.content.single { it.id == deleted.id }.deletedAt)
        assertTrue(admin.totalElements > public.totalElements)
        assertEquals(0, em.unwrap(Session::class.java).statistics.entityCount)
    }

    @Test fun `authentication projects credentials and excludes deleted accounts`() {
        val username = "projection-${UUID.randomUUID()}"
        val user = User(username, "stored-password-hash", UserRole.ADMIN, Instant.now().plusSeconds(3600))
        val deleted = User("deleted-$username", "hash", UserRole.ADMIN, Instant.now().plusSeconds(3600)).apply { delete(actor) }
        em.persist(user)
        em.persist(deleted)
        em.flush()
        em.clear()
        val credentials = assertNotNull(users.findByUsername(username))
        assertEquals(user.id, credentials.id)
        assertEquals(user.password, credentials.password)
        assertEquals(UserRole.ADMIN, credentials.role)
        assertNull(users.findByUsername(deleted.username))
        assertEquals(0, em.unwrap(Session::class.java).statistics.entityCount)
    }
}
