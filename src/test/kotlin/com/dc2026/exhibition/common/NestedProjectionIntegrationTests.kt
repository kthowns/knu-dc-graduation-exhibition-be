package com.dc2026.exhibition.common

import com.dc2026.exhibition.auth.domain.model.UserRole
import com.dc2026.exhibition.auth.domain.entity.User
import com.dc2026.exhibition.backoffice.application.service.DesignerAccountService
import com.dc2026.exhibition.common.exception.BusinessException
import com.dc2026.exhibition.common.exception.CommonErrorCode
import com.dc2026.exhibition.designer.application.service.DesignerService
import com.dc2026.exhibition.professor.application.service.ProfessorService
import com.dc2026.exhibition.committee.application.service.CommitteeService
import com.dc2026.exhibition.common.model.AuthUser
import com.dc2026.exhibition.designer.application.repository.DesignerRepository
import com.dc2026.exhibition.designer.domain.entity.*
import com.dc2026.exhibition.designer.domain.model.*
import com.dc2026.exhibition.project.application.service.ProjectService
import com.dc2026.exhibition.project.domain.entity.*
import com.dc2026.exhibition.project.domain.model.*
import com.dc2026.exhibition.professor.application.repository.ProfessorRepository
import com.dc2026.exhibition.professor.domain.entity.*
import com.dc2026.exhibition.professor.domain.model.ProfessorContactType
import com.dc2026.exhibition.committee.application.repository.CommitteeRepository
import com.dc2026.exhibition.committee.domain.entity.*
import com.dc2026.exhibition.committee.domain.model.CommitteeMemberType
import com.dc2026.exhibition.support.PostgreSqlTestConfiguration
import jakarta.persistence.EntityManager
import org.hibernate.SessionFactory
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.data.domain.PageRequest
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.test.context.ActiveProfiles
import org.springframework.transaction.annotation.Transactional
import java.util.UUID
import java.time.Instant
import kotlin.test.*

@SpringBootTest
@ActiveProfiles("integration")
@Import(PostgreSqlTestConfiguration::class)
@Transactional
class NestedProjectionIntegrationTests {
    @Autowired private lateinit var em: EntityManager
    @Autowired private lateinit var projects: ProjectService
    @Autowired private lateinit var designers: DesignerRepository
    @Autowired private lateinit var professors: ProfessorRepository
    @Autowired private lateinit var teams: CommitteeRepository
    @Autowired private lateinit var designerReads: DesignerService
    @Autowired private lateinit var professorReads: ProfessorService
    @Autowired private lateinit var committeeReads: CommitteeService
    @Autowired private lateinit var accounts: DesignerAccountService
    @Autowired private lateinit var accountQueries: com.dc2026.exhibition.backoffice.application.repository.DesignerAccountRepository
    private val actor = UUID.randomUUID()

    @BeforeEach fun authenticate() {
        SecurityContextHolder.getContext().authentication = UsernamePasswordAuthenticationToken.authenticated(
            AuthUser(actor, UserRole.ADMIN), null, listOf(SimpleGrantedAuthority("ROLE_ADMIN")))
    }
    @AfterEach fun clearAuthentication() = SecurityContextHolder.clearContext()

    private fun <T> queries(expected: Long, read: () -> T): T {
        val statistics = em.entityManagerFactory.unwrap(SessionFactory::class.java).statistics
        val enabled = statistics.isStatisticsEnabled
        statistics.isStatisticsEnabled = true
        statistics.clear()
        return try {
            val response = read()
            assertEquals(expected, statistics.prepareStatementCount, "SQL statement count")
            assertEquals(0L, statistics.entityLoadCount, "DTO reads must not load entities")
            response
        } finally { statistics.isStatisticsEnabled = enabled }
    }

    private fun missing(read: () -> Any) = queries(1) {
        assertEquals(CommonErrorCode.RESOURCE_NOT_FOUND, assertFailsWith<BusinessException> { read() }.errorCode)
    }

    @Test fun `backoffice ownership is applied in each DTO query without an authorization lookup`() {
        val suffix = UUID.randomUUID().toString()
        val own = Designer("own-$suffix", "intro", DesignerMajorType.VISUAL, "Own").also(em::persist)
        val other = Designer("other-$suffix", "intro", DesignerMajorType.VISUAL, "Other").also(em::persist)
        val ownProject = Project(own, "own-project-$suffix", ProjectType.VISUAL, "body").also(em::persist)
        val otherProject = Project(other, "other-project-$suffix", ProjectType.VISUAL, "body").also(em::persist)
        em.flush()
        em.clear()
        val ownId = requireNotNull(own.id)
        SecurityContextHolder.getContext().authentication = UsernamePasswordAuthenticationToken.authenticated(
            AuthUser(actor, UserRole.DESIGNER, ownId), null, listOf(SimpleGrantedAuthority("ROLE_DESIGNER")))

        assertEquals(ownId, queries(1) { designerReads.getBackofficeDesigner(ownId) }.id)
        missing { designerReads.getBackofficeDesigner(requireNotNull(other.id)) }
        assertEquals(ownProject.id, queries(1) { projects.getBackofficeProject(requireNotNull(ownProject.id)) }.id)
        missing { projects.getBackofficeProject(requireNotNull(otherProject.id)) }
        assertEquals(listOf(ownId), queries(1) { projects.getDesignerOptions() }.map { it.id })
    }

    @Test fun `all dictionary ordered queries use consistent Korean and numbered string ordering`() {
        val suffix = UUID.randomUUID().toString().take(4)
        val names = listOf("나", "가나", "가2", "가가", "가1").map { "$it-$suffix" }
        val expected = listOf("가1", "가2", "가가", "가나", "나").map { "$it-$suffix" }
        val owners = names.map { Designer(it, "intro", DesignerMajorType.VISUAL, "English").also(em::persist) }
        val projectOwner = owners.first()
        val works = names.map { Project(projectOwner, it, ProjectType.VISUAL, "body").also(em::persist) }
        val tags = names.map { Hashtag(it).also(em::persist) }
        tags.forEach { em.persist(ProjectHashtag(works.first(), it)) }
        val team = CommitteeTeam("collation-$suffix").also(em::persist)
        names.forEach { em.persist(Committee(team, it, CommitteeMemberType.MEMBER)) }
        val leader = Committee(team, "하-$suffix", CommitteeMemberType.LEADER).also(em::persist)
        em.flush()
        em.clear()

        val ids = owners.map { it.id }.toSet()
        assertEquals(expected, designers.findOptions().filter { it.id in ids }.map { it.name })
        assertEquals(expected, accountQueries.findAvailableDesigners().filter { it.id in ids }.map { it.name })
        assertEquals(expected, designerReads.getDesigner(requireNotNull(projectOwner.id)).projects.map { it.title })
        val ascending = projects.getProjects(0, 2, projectOwner.id, null)
        assertEquals(expected.take(2), ascending.content.map { it.title })
        assertEquals(expected.drop(2).take(2), projects.getProjects(1, 2, projectOwner.id, null).content.map { it.title })
        assertEquals(expected.reversed(), projects.getProjects(0, 20, projectOwner.id, null, "title,desc").content.map { it.title })
        assertEquals(expected, projects.getHashtags(0, 100, suffix).content.map { it.name })
        assertEquals(expected, projects.getProject(requireNotNull(works.first().id)).hashtags.map { it.hashtagName })
        val memberOrder = listOf(leader.name) + expected
        val teamId = requireNotNull(team.id)
        assertEquals(memberOrder, teams.findTeamResponses().single { it.id == teamId }.members.map { it.name })
        assertEquals(memberOrder, teams.findTeamResponse(teamId)!!.members.map { it.name })
        assertEquals(memberOrder, teams.findMemberResponses(teamId)!!.map { it.name })
        assertEquals(memberOrder, teams.findMemberResponses(listOf(teamId)).map { it.name })
        assertEquals(memberOrder, teams.findActiveMembers(listOf(teamId)).map { it.name })

    }

    @Test fun `file contact and icon endpoints distinguish missing parents from empty children in one query`() {
        val owner = Designer("children-${UUID.randomUUID()}", "intro", DesignerMajorType.VISUAL, "Owner")
        val emptyOwner = Designer("empty-${UUID.randomUUID()}", "intro", DesignerMajorType.VISUAL, "Empty")
        val deletedOwner = Designer("deleted-${UUID.randomUUID()}", "intro", DesignerMajorType.VISUAL, "Deleted").apply { delete(actor) }
        listOf(owner, emptyOwner, deletedOwner).forEach(em::persist)
        repeat(2) {
            em.persist(DesignerContact(owner, DesignerContactType.EMAIL, "child$it@example.com"))
            em.persist(DesignerIcon(owner, "/api/images/child$it.png", DesignerIconType.entries[it]))
        }
        em.persist(DesignerContact(emptyOwner, DesignerContactType.EMAIL, "deleted").apply { delete(actor) })
        em.persist(DesignerIcon(emptyOwner, "/api/images/deleted.png", DesignerIconType.BLACK).apply { delete(actor) })
        em.persist(DesignerContact(deletedOwner, DesignerContactType.EMAIL, "hidden"))
        em.persist(DesignerIcon(deletedOwner, "/api/images/hidden.png", DesignerIconType.BLACK))
        val project = Project(owner, "children-${UUID.randomUUID()}", ProjectType.DS, "body")
        val empty = Project(owner, "empty-${UUID.randomUUID()}", ProjectType.DS, "body")
        val deleted = Project(owner, "deleted-${UUID.randomUUID()}", ProjectType.DS, "body").apply { delete(actor) }
        val hidden = Project(deletedOwner, "hidden-${UUID.randomUUID()}", ProjectType.DS, "body")
        listOf(project, empty, deleted, hidden).forEach(em::persist)
        repeat(2) { em.persist(ProjectFile(project, ProjectFileType.IMAGE, it, "/api/images/file$it.png")) }
        em.persist(ProjectFile(empty, ProjectFileType.IMAGE, 0, "/api/images/deleted.png").apply { delete(actor) })
        em.persist(ProjectFile(deleted, ProjectFileType.IMAGE, 0, "/api/images/hidden.png"))
        em.persist(ProjectFile(hidden, ProjectFileType.IMAGE, 0, "/api/images/hidden-owner.png"))
        em.flush()
        em.clear()

        val ownerId = requireNotNull(owner.id)
        assertEquals(2, queries(1) { designerReads.getDesignerContacts(ownerId) }.size)
        assertEquals(2, queries(1) { designerReads.getDesignerIcons(ownerId) }.size)
        assertEquals(listOf(0, 1), queries(1) { projects.getFiles(requireNotNull(project.id)) }.map { it.priority })
        assertTrue(queries(1) { designerReads.getDesignerContacts(requireNotNull(emptyOwner.id)) }.isEmpty())
        assertTrue(queries(1) { designerReads.getDesignerIcons(requireNotNull(emptyOwner.id)) }.isEmpty())
        assertTrue(queries(1) { projects.getFiles(requireNotNull(empty.id)) }.isEmpty())
        for (id in listOf(requireNotNull(deletedOwner.id), UUID.randomUUID())) {
            missing { designerReads.getDesignerContacts(id) }
            missing { designerReads.getDesignerIcons(id) }
        }
        for (id in listOf(requireNotNull(deleted.id), requireNotNull(hidden.id), UUID.randomUUID())) {
            missing { projects.getFiles(id) }
        }
    }

    @Test fun `available designers exclude active and expired accounts but allow deleted accounts in one query`() {
        val token = UUID.randomUUID().toString()
        val free = Designer("a-$token", "intro", DesignerMajorType.VISUAL, "Free")
        val linked = Designer("b-$token", "intro", DesignerMajorType.VISUAL, "Linked")
        val expired = Designer("c-$token", "intro", DesignerMajorType.VISUAL, "Expired")
        val released = Designer("d-$token", "intro", DesignerMajorType.VISUAL, "Released")
        val deleted = Designer("e-$token", "intro", DesignerMajorType.VISUAL, "Deleted").apply { delete(actor) }
        listOf(free, linked, expired, released, deleted).forEach(em::persist)
        em.persist(User("linked-$token", "hash", UserRole.DESIGNER, Instant.now().plusSeconds(3600), linked.id))
        em.persist(User("expired-$token", "hash", UserRole.DESIGNER, Instant.now().minusSeconds(3600), expired.id))
        em.persist(User("released-$token", "hash", UserRole.DESIGNER, Instant.now().plusSeconds(3600), released.id).apply { delete(actor) })
        em.flush()
        em.clear()
        val options = queries(1) { accounts.getAvailableDesigners() }.filter { it.name.endsWith(token) }
        assertEquals(listOf(free.id, released.id), options.map { it.id })
        assertEquals(listOf(free.name, released.name), options.map { it.name })
        assertTrue(options.all { it.majorType == DesignerMajorType.VISUAL })
    }

    @Test fun `designer and project details use one query with complete deduplicated nested collections`() {
        val owner = Designer("nested-${UUID.randomUUID()}", "intro", DesignerMajorType.VISUAL, "English")
        val emptyOwner = Designer("empty-${UUID.randomUUID()}", "intro", DesignerMajorType.VISUAL, "Empty")
        listOf(owner, emptyOwner).forEach(em::persist)
        repeat(2) {
            em.persist(DesignerContact(owner, DesignerContactType.EMAIL, "contact$it@example.com"))
            em.persist(DesignerIcon(owner, "/api/images/icon$it.png", DesignerIconType.entries[it]))
        }
        em.persist(DesignerContact(owner, DesignerContactType.ETC, "deleted").apply { delete(actor) })
        val a = Project(owner, "a-${UUID.randomUUID()}", ProjectType.VISUAL, "body")
        val b = Project(owner, "b-${UUID.randomUUID()}", ProjectType.DS, "body")
        val empty = Project(emptyOwner, "empty-${UUID.randomUUID()}", ProjectType.DS, "body")
        listOf(a, b, empty).forEach(em::persist)
        em.persist(Project(owner, "deleted-${UUID.randomUUID()}", ProjectType.DS, "body").apply { delete(actor) })
        repeat(2) {
            em.persist(ProjectFile(a, ProjectFileType.IMAGE, it, "/api/images/file$it.png"))
            val tag = Hashtag("t$it-${UUID.randomUUID().toString().take(4)}")
            em.persist(tag)
            em.persist(ProjectHashtag(a, tag))
        }
        em.persist(ProjectFile(a, ProjectFileType.IMAGE, 9, "/api/images/deleted.png").apply { delete(actor) })
        val deletedTag = Hashtag("d-${UUID.randomUUID().toString().take(5)}").apply { delete(actor) }
        em.persist(deletedTag)
        em.persist(ProjectHashtag(a, deletedTag))
        em.flush()
        em.clear()

        val detail = queries(1) { projects.getProject(requireNotNull(a.id)) }
        assertEquals(2, detail.designer.contacts.size)
        assertEquals(2, detail.designer.icons.size)
        assertEquals(2, detail.hashtags.size)
        assertEquals(listOf(0, 1), detail.files.map { it.priority })
        val designer = queries(1) { assertNotNull(designers.findDetailResponse(requireNotNull(owner.id))) }
        assertEquals(listOf(a.id, b.id), designer.projects.map { it.id })
        assertEquals(2, designer.contacts.size)
        assertEquals(2, designer.icons.size)
        val old = queries(1) { assertNotNull(designers.findResponse(requireNotNull(owner.id))) }
        assertEquals(2, old.contacts.size)
        assertEquals(2, old.icons.size)
        val noChildren = queries(1) { projects.getProject(requireNotNull(empty.id)) }
        assertTrue(noChildren.files.isEmpty())
        assertTrue(noChildren.hashtags.isEmpty())
        assertTrue(noChildren.designer.contacts.isEmpty())
        assertTrue(noChildren.designer.icons.isEmpty())
        queries(3) { designers.findResponses(PageRequest.of(0, 1), DesignerMajorType.VISUAL) }
        val missing = UUID.randomUUID()
        assertNull(queries(1) { designers.findDetailResponse(missing) })
    }

    @Test fun `professor page retains complete contacts without paging joined rows`() {
        val campus = UUID.randomUUID().toString()
        val first = Professor("first", campus, "lab", 10001, primaryMajor = "Design")
        val second = Professor("second", campus, "lab", 10002, primaryMajor = "Design")
        listOf(first, second).forEach(em::persist)
        repeat(2) { em.persist(ProfessorContact(first, ProfessorContactType.EMAIL, "p$it@example.com")) }
        em.persist(ProfessorContact(first, ProfessorContactType.EMAIL, "deleted").apply { delete(actor) })
        em.flush()
        em.clear()
        val page = queries(3) { professors.findResponses(PageRequest.of(0, 1), campus) }
        assertEquals(first.id, page.content.single().id)
        assertEquals(2, page.content.single().contacts.size)
        assertEquals(2L, page.totalElements)
        assertTrue(page.hasNext())
        val next = queries(3) { professors.findResponses(PageRequest.of(1, 1), campus) }
        assertEquals(second.id, next.content.single().id)
        assertTrue(next.content.single().contacts.isEmpty())
        assertFalse(next.hasNext())
        assertEquals(2, queries(1) { assertNotNull(professors.findResponse(requireNotNull(first.id))) }.contacts.size)
        assertNull(queries(1) { professors.findResponse(UUID.randomUUID()) })
        assertEquals(2, queries(1) { professorReads.getContacts(requireNotNull(first.id)) }.size)
        assertTrue(queries(1) { professorReads.getContacts(requireNotNull(second.id)) }.isEmpty())
        missing { professorReads.getContacts(UUID.randomUUID()) }
        em.createNativeQuery("update professors set deleted_at = CURRENT_TIMESTAMP where id = :id")
            .setParameter("id", first.id).executeUpdate()
        missing { professorReads.getContacts(requireNotNull(first.id)) }
    }

    @Test fun `committee nested projection keeps empty teams and ordered active members in one query`() {
        val team = CommitteeTeam(UUID.randomUUID().toString().take(30))
        val empty = CommitteeTeam(UUID.randomUUID().toString().take(30))
        listOf(team, empty).forEach(em::persist)
        em.persist(Committee(team, "member", CommitteeMemberType.MEMBER))
        em.persist(Committee(team, "leader", CommitteeMemberType.LEADER))
        em.persist(Committee(team, "deleted", CommitteeMemberType.MEMBER).apply { delete(actor) })
        em.flush()
        em.clear()
        val detail = queries(1) { assertNotNull(teams.findTeamResponse(requireNotNull(team.id))) }
        assertEquals(listOf("leader", "member"), detail.members.map { it.name })
        val all = queries(1) { teams.findTeamResponses() }
        assertTrue(all.single { it.id == empty.id }.members.isEmpty())
        assertEquals(2, all.single { it.id == team.id }.members.size)
        assertNull(queries(1) { teams.findTeamResponse(UUID.randomUUID()) })
        assertEquals(listOf("leader", "member"), queries(1) { committeeReads.getMembers(requireNotNull(team.id)) }.map { it.name })
        assertTrue(queries(1) { committeeReads.getMembers(requireNotNull(empty.id)) }.isEmpty())
        missing { committeeReads.getMembers(UUID.randomUUID()) }
        em.createNativeQuery("update committee_teams set deleted_at = CURRENT_TIMESTAMP where id = :id")
            .setParameter("id", team.id).executeUpdate()
        missing { committeeReads.getMembers(requireNotNull(team.id)) }
    }
}
