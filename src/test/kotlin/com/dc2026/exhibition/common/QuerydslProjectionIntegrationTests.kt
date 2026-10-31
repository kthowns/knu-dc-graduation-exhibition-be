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
        // Keep the backoffice's createdAt ordering deterministic independently of public name sorting.
        em.createNativeQuery("UPDATE designers SET created_at = :time WHERE id = :id")
            .setParameter("time", Instant.parse("2000-01-01T00:00:00Z")).setParameter("id", first.id).executeUpdate()
        em.createNativeQuery("UPDATE designers SET created_at = :time WHERE id = :id")
            .setParameter("time", Instant.parse("2000-01-02T00:00:00Z")).setParameter("id", second.id).executeUpdate()
        em.clear()

        val page = designers.getDesignerSummaries(0, 1, DesignerMajorType.INDUSTRIAL, "summary-")
        val summary = page.content.single()
        assertEquals(first.id, summary.id)
        assertEquals(first.name, summary.name)
        assertEquals("First English", summary.englishName)
        assertEquals(DesignerMajorType.INDUSTRIAL, summary.majorType)
        assertEquals(setOf(black.id, hovered.id), summary.icons.map { it.id }.toSet())
        assertEquals(2L, page.totalElements)
        assertTrue(page.hasNext)
        val next = designers.getDesignerSummaries(1, 1, DesignerMajorType.INDUSTRIAL, "summary-")
        assertEquals(second.id, next.content.single().id)
        assertTrue(next.content.single().icons.isEmpty())
        assertFalse(next.hasNext)
        assertTrue(designers.getDesignerSummaries(2, 1, DesignerMajorType.INDUSTRIAL, "summary-").content.isEmpty())
        assertEquals(0, em.unwrap(Session::class.java).statistics.entityCount)

        // Backoffice still receives its full response, including contact counts.
        val admin = designers.getDesigners(0, 1, DesignerMajorType.INDUSTRIAL).content.single()
        assertEquals(first.id, admin.id)
        assertEquals("private description", admin.description)
        assertEquals("private@example.com", admin.contacts.single().content)
    }

    @Test fun `Korean name sorting keeps numbered names in 가나다 order across pages`() {
        val names = listOf("하태영", "이은영(02)", "김훤", "이인서", "이은영(01)", "강정훈")
        names.forEach { em.persist(Designer(it, "description", DesignerMajorType.VISUAL, "KoreanSortRegression")) }
        em.flush()
        em.clear()

        val expected = listOf("강정훈", "김훤", "이은영(01)", "이은영(02)", "이인서", "하태영")
        for ((sort, orderedNames) in listOf("name,asc" to expected, "name,desc" to expected.reversed())) {
            val pages = (0..2).map { designers.getDesignerSummaries(it, 2, null, "KoreanSortRegression", sort) }
            assertEquals(orderedNames, pages.flatMap { it.content }.map { it.name })
            assertTrue(pages.all { it.totalElements == 6L && it.totalPages == 3 })
            assertEquals(listOf(true, true, false), pages.map { it.hasNext })
            assertEquals(orderedNames, designers.getDesignerSummaries(0, 100, null, "KoreanSortRegression", sort)
                .content.map { it.name })
        }
    }

    @Test fun `summary search combines Korean and English names major sorting and stable pagination`() {
        val a = Designer("검색검증A", "hidden", DesignerMajorType.INDUSTRIAL, "SearchToken Alpha")
        val sameName = Designer("검색검증A", "hidden", DesignerMajorType.VISUAL, "SearchToken Beta")
        val b = Designer("검색검증B", "hidden", DesignerMajorType.INDUSTRIAL, "SearchToken Gamma")
        val englishOnly = Designer("검색검증C", "hidden", DesignerMajorType.VISUAL, "EngOnly Match")
        val deleted = Designer("검색검증D", "hidden", DesignerMajorType.INDUSTRIAL, "SearchToken Deleted").apply { delete(actor) }
        listOf(a, sameName, b, englishOnly, deleted).forEach(em::persist)
        em.persist(DesignerIcon(a, "/api/images/search-black.png", DesignerIconType.BLACK))
        em.persist(DesignerIcon(a, "/api/images/search-hover.png", DesignerIconType.HOVERED))
        em.flush()
        // PostgreSQL UUID order compares the unsigned UUID bytes.
        val tied = listOf(a, sameName).sortedBy { it.id.toString() }.map { it.id }
        em.clear()

        val asc = designers.getDesignerSummaries(0, 2, null, "  검색검증  ", "name,asc")
        assertEquals(tied, asc.content.map { it.id })
        assertEquals(4L, asc.totalElements)
        assertEquals(2, asc.totalPages)
        assertTrue(asc.hasNext)
        assertEquals(2, asc.content.single { it.id == a.id }.icons.size)
        val next = designers.getDesignerSummaries(1, 2, null, "검색검증", "name,asc")
        assertEquals(listOf(b.id, englishOnly.id), next.content.map { it.id })
        assertFalse(next.hasNext)
        assertEquals(4, (asc.content + next.content).map { it.id }.toSet().size)
        val desc = designers.getDesignerSummaries(0, 10, null, "검색검증", "name,desc")
        assertEquals(listOf(englishOnly.id, b.id) + tied, desc.content.map { it.id })

        val filtered = designers.getDesignerSummaries(0, 1, DesignerMajorType.INDUSTRIAL, "sEaRcHtOkEn", "name,desc")
        assertEquals(b.id, filtered.content.single().id)
        assertEquals(2L, filtered.totalElements)
        assertEquals(2, filtered.totalPages)
        assertTrue(filtered.hasNext)
        val filteredNext = designers.getDesignerSummaries(1, 1, DesignerMajorType.INDUSTRIAL, "searchtoken", "name,desc")
        assertEquals(a.id, filteredNext.content.single().id)
        assertFalse(filteredNext.hasNext)
        val beyond = designers.getDesignerSummaries(2, 1, DesignerMajorType.INDUSTRIAL, "searchtoken", "name,desc")
        assertTrue(beyond.content.isEmpty())
        assertEquals(2L, beyond.totalElements)
        assertEquals(2, beyond.totalPages)
        assertFalse(beyond.hasNext)
        assertEquals(englishOnly.id, designers.getDesignerSummaries(0, 10, null, "gonly").content.single().id)
        val missing = designers.getDesignerSummaries(0, 2, null, "no-matching-designer-123")
        assertEquals(0L, missing.totalElements)
        assertEquals(0, missing.totalPages)
        assertTrue(missing.content.isEmpty())
        assertFalse(missing.hasNext)
        assertEquals(0, em.unwrap(Session::class.java).statistics.entityCount)
    }

    @Test fun `summary search treats wildcard characters literally and ignores blank keywords`() {
        val literal = Designer("literal%_name", "intro", DesignerMajorType.VISUAL, "LiteralPercent")
        val ordinary = Designer("literal-other-name", "intro", DesignerMajorType.VISUAL, "Ordinary")
        listOf(literal, ordinary).forEach(em::persist)
        em.flush()
        em.clear()
        assertEquals(literal.id, designers.getDesignerSummaries(0, 10, null, "%_").content.single().id)
        val unfiltered = designers.getDesignerSummaries(0, 100, null)
        val blank = designers.getDesignerSummaries(0, 100, null, "   ")
        assertEquals(unfiltered, blank)
        for (sort in listOf("id,asc", "name,wrong", "name", "name,asc,desc")) {
            assertFailsWith<com.dc2026.exhibition.common.exception.BusinessException> {
                designers.getDesignerSummaries(0, 20, null, null, sort)
            }
        }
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
