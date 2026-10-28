package com.dc2026.exhibition.backoffice

import com.dc2026.exhibition.auth.domain.model.UserRole
import com.dc2026.exhibition.common.model.AuthUser
import com.dc2026.exhibition.designer.application.service.DesignerService
import com.dc2026.exhibition.support.PostgreSqlTestConfiguration
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.assertFailsWith
import com.dc2026.exhibition.common.exception.BusinessException

@SpringBootTest
@ActiveProfiles("integration")
@Import(PostgreSqlTestConfiguration::class)
class AdminDesignerIntegrationTests {
    @Autowired private lateinit var context: WebApplicationContext
    @Autowired private lateinit var designers: DesignerService
    private lateinit var mvc: MockMvc
    private val actor = UsernamePasswordAuthenticationToken.authenticated(
        AuthUser(UUID.randomUUID(), UserRole.ADMIN), null, listOf(SimpleGrantedAuthority("ROLE_ADMIN"))
    )

    @BeforeEach
    fun setup() {
        com.dc2026.exhibition.support.persistSessionAdmin(context, (actor.principal as AuthUser).id)
        mvc = MockMvcBuilders.webAppContextSetup(context).apply<DefaultMockMvcBuilder>(springSecurity()).build()
    }

    @Test
    fun `designer forms render and CRUD includes contacts and both profile images`() {
        mvc.perform(get("/admin/designers/new").with(authentication(actor))).andExpect(status().isOk)
        val name = "백오피스-${UUID.randomUUID()}"
        val created = mvc.perform(post("/admin/designers").with(authentication(actor)).with(csrf())
            .param("name", name).param("description", "소개").param("majorType", "VISUAL").param("englishName", "English Name"))
            .andExpect(status().is3xxRedirection).andReturn().response.redirectedUrl!!
        val id = UUID.fromString(created.substringAfterLast('/'))
        val page = mvc.perform(get(created).with(authentication(actor))).andExpect(status().isOk).andReturn().response
        assertTrue(page.contentAsString.contains("BLACK"))
        assertTrue(page.contentAsString.contains("HOVERED"))
        mvc.perform(post(created).with(authentication(actor)).with(csrf())
            .param("name", name).param("description", "수정한 소개").param("majorType", "INDUSTRIAL").param("englishName", "English Name"))
            .andExpect(status().is3xxRedirection)
        assertEquals("수정한 소개", designers.getDesigner(id).description)
        mvc.perform(post("$created/contacts").with(authentication(actor)).with(csrf())
            .param("type", "ETC").param("content", "designer@example.com")
            .param("url", "https://example.com/portfolio")).andExpect(status().is3xxRedirection)
        val contact = designers.getDesigner(id).contacts.single()
        assertEquals("https://example.com/portfolio", contact.url)
        assertEquals("ETC", contact.type.name)
        val contactPage = mvc.perform(get(created).with(authentication(actor))).andExpect(status().isOk)
            .andReturn().response.contentAsString
        assertTrue(contactPage.contains("https://example.com/portfolio"))
        mvc.perform(post("$created/contacts/${contact.id}").with(authentication(actor)).with(csrf())
            .param("type", "PHONE").param("content", "010-1234-5678")).andExpect(status().is3xxRedirection)
        assertEquals("010-1234-5678", designers.getDesigner(id).contacts.single().content)
        mvc.perform(post("$created/contacts").with(authentication(actor)).with(csrf())
            .param("type", "EMAIL").param("content", ""))
            .andExpect(status().is3xxRedirection)
        assertEquals(1, designers.getDesigner(id).contacts.size)
        for (type in listOf("BLACK", "HOVERED")) {
            mvc.perform(post("$created/icons").with(authentication(actor)).with(csrf())
                .param("type", type).param("url", "/api/images/$type.png")).andExpect(status().is3xxRedirection)
        }
        val icon = designers.getDesigner(id).icons.first()
        mvc.perform(post("$created/icons/${icon.id}").with(authentication(actor)).with(csrf())
            .param("type", icon.type.name).param("url", "/api/images/replaced.png")).andExpect(status().is3xxRedirection)
        assertTrue(designers.getDesigner(id).icons.any { it.url == "/api/images/replaced.png" })
        mvc.perform(post("$created/icons").with(authentication(actor)).with(csrf())
            .param("type", "BLACK").param("url", "javascript:alert(1)"))
            .andExpect(status().is3xxRedirection)
        assertEquals(2, designers.getDesigner(id).icons.size)
        mvc.perform(post("/admin/designers/${UUID.randomUUID()}/contacts/${contact.id}")
            .with(authentication(actor)).with(csrf()).param("type", "EMAIL").param("content", "other@example.com"))
            .andExpect(status().is3xxRedirection)
        assertEquals("010-1234-5678", designers.getDesigner(id).contacts.single().content)
        mvc.perform(get(created).with(authentication(actor))).andExpect(status().isOk)
        mvc.perform(get("/admin/designers").param("majorType", "INDUSTRIAL").with(authentication(actor)))
            .andExpect(status().isOk)
        mvc.perform(post("$created/contacts/${contact.id}/delete").with(authentication(actor)).with(csrf()))
            .andExpect(status().is3xxRedirection)
        assertTrue(designers.getDesigner(id).contacts.isEmpty())
        mvc.perform(post("$created/icons/${icon.id}/delete").with(authentication(actor)).with(csrf()))
            .andExpect(status().is3xxRedirection)
        assertEquals(1, designers.getDesigner(id).icons.size)
        mvc.perform(post("$created/delete").with(authentication(actor)).with(csrf()))
            .andExpect(status().is3xxRedirection)
        assertFailsWith<BusinessException> { designers.getDesigner(id) }
        mvc.perform(get(created).with(authentication(actor))).andExpect(status().isNotFound)
    }

    @Test
    fun `validation preserves form and duplicate designer shows readable error`() {
        val invalid = mvc.perform(post("/admin/designers").with(authentication(actor)).with(csrf())
            .param("name", "").param("description", "보존할 소개").param("majorType", "VISUAL").param("englishName", "English Name"))
            .andExpect(status().isOk).andReturn().response.contentAsString
        assertTrue(invalid.contains("보존할 소개"))
        assertTrue(invalid.contains("이름을 입력해주세요"))
        val missingMajor = mvc.perform(post("/admin/designers").with(authentication(actor)).with(csrf())
            .param("name", "미입력").param("description", "소개"))
            .andExpect(status().isOk).andReturn().response.contentAsString
        assertTrue(missingMajor.contains("전공을 선택해주세요"))
        val name = "중복-${UUID.randomUUID()}"
        mvc.perform(post("/admin/designers").with(authentication(actor)).with(csrf())
            .param("name", name).param("description", "소개").param("majorType", "VISUAL").param("englishName", "English Name"))
            .andExpect(status().is3xxRedirection)
        val duplicate = mvc.perform(post("/admin/designers").with(authentication(actor)).with(csrf())
            .param("name", name).param("description", "소개").param("majorType", "VISUAL").param("englishName", "English Name"))
            .andExpect(status().isOk).andReturn().response.contentAsString
        assertTrue(duplicate.contains("notice-error"))
        mvc.perform(get("/admin/designers/not-a-uuid").with(authentication(actor))).andExpect(status().isBadRequest)
    }

    @Test
    fun `mutations reject anonymous non admin and missing CSRF`() {
        mvc.perform(post("/admin/designers").with(csrf())).andExpect(status().is3xxRedirection)
        mvc.perform(post("/admin/designers").with(user("viewer").roles("USER")).with(csrf()))
            .andExpect(status().isForbidden)
        mvc.perform(post("/admin/designers").with(authentication(actor))).andExpect(status().isForbidden)
    }
}
