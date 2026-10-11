package com.dc2026.exhibition.committee

import com.dc2026.exhibition.auth.domain.model.UserRole
import com.dc2026.exhibition.common.model.AuthUser
import com.dc2026.exhibition.common.exception.BusinessException
import com.dc2026.exhibition.committee.application.service.CommitteeService
import com.dc2026.exhibition.committee.domain.exception.CommitteeErrorCode
import com.dc2026.exhibition.committee.domain.model.CommitteeMemberType
import com.dc2026.exhibition.committee.presentation.dto.*
import com.dc2026.exhibition.support.PostgreSqlTestConfiguration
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
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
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
class CommitteeIntegrationTests {
    @Autowired private lateinit var service: CommitteeService
    @Autowired private lateinit var context: WebApplicationContext
    @Autowired private lateinit var jdbc: JdbcTemplate
    private lateinit var mvc: MockMvc
    private val actorId = UUID.randomUUID()
    private fun admin() = UsernamePasswordAuthenticationToken.authenticated(
        AuthUser(actorId, UserRole.ADMIN), null, listOf(SimpleGrantedAuthority("ROLE_ADMIN"))
    )
    @BeforeEach fun setup() {
        com.dc2026.exhibition.support.persistSessionAdmin(context, actorId)
        mvc = MockMvcBuilders.webAppContextSetup(context).apply<DefaultMockMvcBuilder>(springSecurity()).build()
    }
    private fun name() = UUID.randomUUID().toString().replace("-", "")
    private fun <T> asAdmin(action: () -> T): T {
        SecurityContextHolder.getContext().authentication = admin()
        return try { action() } finally { SecurityContextHolder.clearContext() }
    }
    private fun team() = asAdmin { service.createTeam(CreateCommitteeTeamRequest(name())) }
    private fun member(teamId: UUID, name: String, type: CommitteeMemberType = CommitteeMemberType.MEMBER) =
        asAdmin { service.createMember(teamId, CreateCommitteeMemberRequest(name, type)) }
    private fun mutate(path: String, vararg fields: Pair<String, String>) = mvc.perform(
        post(path).with(authentication(admin())).with(csrf()).apply { fields.forEach { param(it.first, it.second) } }
    ).andExpect(status().is3xxRedirection).andReturn()

    @Test fun `admin team and member CRUD renders and soft deletes cascade retaining rows`() {
        val response = mutate("/admin/committee-teams", "name" to name())
        val path = response.response.redirectedUrl!!
        val id = UUID.fromString(path.substringAfterLast('/'))
        assertTrue(service.getMembers(id).isEmpty())
        mutate(path, "name" to "<팀>")
        mutate("$path/members", "name" to "팀장", "type" to "LEADER")
        val leader = service.getMembers(id).single()
        mutate("$path/members/${leader.id}", "name" to "수정된 팀장", "type" to "MEMBER")
        assertEquals("수정된 팀장", service.getMembers(id).single().name)
        assertEquals(CommitteeMemberType.MEMBER, service.getMembers(id).single().type)
        val page = mvc.perform(get(path).with(authentication(admin()))).andExpect(status().isOk).andReturn().response.contentAsString
        assertTrue(page.contains("&lt;팀&gt;"))
        assertTrue(page.contains("수정된 팀장"))
        mvc.perform(get("/admin/committee-teams").with(authentication(admin()))).andExpect(status().isOk)
        mutate("$path/members/${leader.id}/delete")
        assertTrue(service.getMembers(id).isEmpty())
        val newMember = member(id, "수정된 팀장")
        mutate("$path/delete")
        assertFailsWith<BusinessException> { service.getTeam(id) }
        assertTrue(service.getTeams().none { it.id == id })
        assertEquals(1, jdbc.queryForObject("select count(*) from committee_teams where id = ? and deleted_at is not null and deleted_by = ?", Int::class.java, id, actorId))
        for (memberId in listOf(leader.id, newMember.id)) {
            assertEquals(1, jdbc.queryForObject("select count(*) from committees where id = ? and deleted_at is not null and deleted_by = ?", Int::class.java, memberId, actorId))
        }
        mvc.perform(get("/api/v1/committee-teams/$id/members")).andExpect(status().isNotFound)
    }

    @Test fun `only active names are unique and deleted names can be recreated or reused on update`() {
        val original = team()
        assertEquals(CommitteeErrorCode.DUPLICATE_TEAM, assertFailsWith<BusinessException> {
            asAdmin { service.createTeam(CreateCommitteeTeamRequest(original.name)) }
        }.errorCode)
        val first = member(original.id, "동일 이름")
        assertEquals(CommitteeErrorCode.DUPLICATE_MEMBER, assertFailsWith<BusinessException> { member(original.id, first.name) }.errorCode)
        asAdmin { service.deleteMember(original.id, first.id, actorId) }
        val replacement = member(original.id, first.name)
        assertNotEquals(first.id, replacement.id)
        val other = member(original.id, "다른 이름")
        asAdmin { service.deleteMember(original.id, replacement.id, actorId) }
        asAdmin { service.updateMember(original.id, other.id, UpdateCommitteeMemberRequest(first.name, CommitteeMemberType.MEMBER)) }
        asAdmin { service.deleteTeam(original.id, actorId) }
        val recreated = asAdmin { service.createTeam(CreateCommitteeTeamRequest(original.name)) }
        assertNotEquals(original.id, recreated.id)
        asAdmin { service.updateTeam(recreated.id, UpdateCommitteeTeamRequest(original.name)) }
        asAdmin { service.deleteTeam(recreated.id, actorId) }
        val another = team()
        asAdmin { service.updateTeam(another.id, UpdateCommitteeTeamRequest(original.name)) }
        assertEquals(original.name, service.getTeam(another.id).name)
    }

    @Test fun `leader limit allows no leader and supports demotion replacement and deleted leader reuse`() {
        val team = team()
        val leader = member(team.id, "첫 팀장", CommitteeMemberType.LEADER)
        val other = member(team.id, "팀원")
        assertEquals(CommitteeErrorCode.LEADER_EXISTS, assertFailsWith<BusinessException> {
            member(team.id, "두 번째 팀장", CommitteeMemberType.LEADER)
        }.errorCode)
        assertEquals(CommitteeErrorCode.LEADER_EXISTS, assertFailsWith<BusinessException> {
            asAdmin { service.updateMember(team.id, other.id, UpdateCommitteeMemberRequest(other.name, CommitteeMemberType.LEADER)) }
        }.errorCode)
        asAdmin { service.updateMember(team.id, leader.id, UpdateCommitteeMemberRequest(leader.name, CommitteeMemberType.MEMBER)) }
        assertTrue(service.getMembers(team.id).none { it.type == CommitteeMemberType.LEADER })
        asAdmin { service.updateMember(team.id, other.id, UpdateCommitteeMemberRequest(other.name, CommitteeMemberType.LEADER)) }
        asAdmin { service.deleteMember(team.id, other.id, actorId) }
        member(team.id, other.name, CommitteeMemberType.LEADER)
        assertEquals(1, service.getMembers(team.id).count { it.type == CommitteeMemberType.LEADER })
    }

    @Test fun `database indexes enforce active duplicates and leader limit independently of service`() {
        val team = team()
        member(team.id, "팀장", CommitteeMemberType.LEADER)
        assertFailsWith<DataIntegrityViolationException> {
            jdbc.update("insert into committee_teams (id,name) values (?,?)", UUID.randomUUID(), team.name)
        }
        assertFailsWith<DataIntegrityViolationException> {
            jdbc.update("insert into committees (id,committee_team_id,name,type) values (?,?,?,?)", UUID.randomUUID(), team.id, "팀장", "MEMBER")
        }
        assertFailsWith<DataIntegrityViolationException> {
            jdbc.update("insert into committees (id,committee_team_id,name,type) values (?,?,?,?)", UUID.randomUUID(), team.id, "다른 팀장", "LEADER")
        }
    }

    @Test fun `public and admin results order teams newest first and members leader first then name ascending`() {
        val older = team()
        val newer = team()
        jdbc.update("update committee_teams set created_at = '2020-01-01T00:00:00Z' where id = ?", older.id)
        jdbc.update("update committee_teams set created_at = '2021-01-01T00:00:00Z' where id = ?", newer.id)
        val leader = member(newer.id, "Zulu Leader", CommitteeMemberType.LEADER)
        val first = member(newer.id, "Alpha Member")
        val second = member(newer.id, "Bravo Member")
        jdbc.update("update committees set created_at = '2020-01-01T00:00:00Z' where id = ?", first.id)
        jdbc.update("update committees set created_at = '2021-01-01T00:00:00Z' where id = ?", second.id)
        assertEquals(listOf(newer.id, older.id), service.getTeams().filter { it.id in listOf(older.id, newer.id) }.map { it.id })
        val expected = listOf(leader.id, first.id, second.id)
        assertEquals(expected, service.getMembers(newer.id).map { it.id })
        assertEquals(expected, service.getTeam(newer.id).members.map { it.id })
        assertEquals(expected, service.getTeams().single { it.id == newer.id }.members.map { it.id })
        val withoutLeaderLast = member(older.id, "Zulu Member")
        val withoutLeaderFirst = member(older.id, "Alpha Member")
        assertEquals(listOf(withoutLeaderFirst.id, withoutLeaderLast.id), service.getMembers(older.id).map { it.id })
        mvc.perform(get("/api/v1/committee-teams")).andExpect(status().isOk)
        mvc.perform(get("/api/v1/committee-teams/${newer.id}/members")).andExpect(status().isOk)
            .andExpect(jsonPath("$.data[0].name").value("Zulu Leader"))
            .andExpect(jsonPath("$.data[1].name").value("Alpha Member"))
            .andExpect(jsonPath("$.data[2].name").value("Bravo Member"))
        val adminPage = mvc.perform(get("/admin/committee-teams/${newer.id}").with(authentication(admin())))
            .andExpect(status().isOk).andReturn().response.contentAsString
        assertTrue(adminPage.indexOf("Zulu Leader") < adminPage.indexOf("Alpha Member"))
        assertTrue(adminPage.indexOf("Alpha Member") < adminPage.indexOf("Bravo Member"))
        mvc.perform(get("/api/v1/committee-teams/invalid/members")).andExpect(status().isBadRequest)
    }

    @Test fun `names roles cross team access ADMIN and CSRF are validated`() {
        val team = team()
        val otherTeam = team()
        val targetMember = member(team.id, "이름")
        for (invalid in listOf(" ", "가".repeat(33))) {
            val result = mutate("/admin/committee-teams", "name" to invalid)
            assertNotNull(result.flashMap["error"])
            assertNotNull(mutate("/admin/committee-teams/${team.id}/members", "name" to invalid, "type" to "MEMBER").flashMap["error"])
        }
        assertNotNull(mutate("/admin/committee-teams/${team.id}/members", "name" to "역할 오류", "type" to "OTHER").flashMap["error"])
        val maximum = "가".repeat(32)
        val valid = asAdmin { service.createTeam(CreateCommitteeTeamRequest(maximum)) }
        member(valid.id, maximum)
        assertFailsWith<BusinessException> {
            asAdmin { service.updateMember(otherTeam.id, targetMember.id, UpdateCommitteeMemberRequest("변경", CommitteeMemberType.LEADER)) }
        }
        assertEquals("이름", service.getMembers(team.id).single().name)
        mvc.perform(post("/admin/committee-teams").with(csrf())).andExpect(status().is3xxRedirection)
        mvc.perform(post("/admin/committee-teams").with(user("viewer").roles("USER")).with(csrf())).andExpect(status().isForbidden)
        mvc.perform(post("/admin/committee-teams").with(authentication(admin()))).andExpect(status().isForbidden)
        mvc.perform(post("/api/v1/committee-teams")).andExpect(status().isMethodNotAllowed)
    }

    @Test fun `concurrent leader creation succeeds once and rejects the second request`() {
        val team = team()
        val ready = CountDownLatch(2)
        val start = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(2)
        try {
            val requests = (1..2).map { number -> pool.submit<Boolean> {
                ready.countDown()
                check(start.await(10, TimeUnit.SECONDS))
                try {
                    member(team.id, "팀장-$number", CommitteeMemberType.LEADER)
                    true
                } catch (exception: BusinessException) {
                    assertEquals(CommitteeErrorCode.LEADER_EXISTS, exception.errorCode)
                    false
                }
            } }
            assertTrue(ready.await(10, TimeUnit.SECONDS))
            start.countDown()
            assertEquals(1, requests.count { it.get(20, TimeUnit.SECONDS) })
            assertEquals(1, service.getMembers(team.id).count { it.type == CommitteeMemberType.LEADER })
        } finally {
            start.countDown()
            pool.shutdownNow()
        }
    }
}
