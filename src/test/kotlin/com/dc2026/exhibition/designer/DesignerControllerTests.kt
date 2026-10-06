package com.dc2026.exhibition.designer

import com.dc2026.exhibition.auth.domain.model.UserRole
import com.dc2026.exhibition.common.exception.GlobalExceptionHandler
import com.dc2026.exhibition.common.exception.BusinessException
import com.dc2026.exhibition.common.exception.CommonErrorCode
import com.dc2026.exhibition.common.model.AuthUser
import com.dc2026.exhibition.designer.application.service.DesignerService
import com.dc2026.exhibition.designer.domain.model.DesignerMajorType
import com.dc2026.exhibition.designer.presentation.controller.AdminDesignerController
import com.dc2026.exhibition.designer.presentation.dto.CreateDesignerRequest
import com.dc2026.exhibition.designer.presentation.dto.DesignerResponse
import com.dc2026.exhibition.designer.presentation.exception.DesignerRequestExceptionHandler
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito.*
import org.springframework.http.MediaType
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.*
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import java.time.Instant
import java.util.UUID

class DesignerControllerTests {
    private val service = mock(DesignerService::class.java)
    private lateinit var mvc: MockMvc

    @BeforeEach
    fun setup() {
        mvc = MockMvcBuilders.standaloneSetup(AdminDesignerController(service))
            .setControllerAdvice(DesignerRequestExceptionHandler(), GlobalExceptionHandler())
            .setCustomArgumentResolvers(AuthenticationPrincipalArgumentResolver())
            .build()
    }

    @AfterEach
    fun cleanup() = SecurityContextHolder.clearContext()

    @Test
    fun `creation returns persisted DTO and 201`() {
        val id = UUID.randomUUID()
        val now = Instant.now()
        `when`(service.createDesigner(CreateDesignerRequest("홍길동", "소개", DesignerMajorType.VISUAL)))
            .thenReturn(DesignerResponse(id, "홍길동", "소개", DesignerMajorType.VISUAL, createdAt = now, updatedAt = now))
        mvc.perform(post("/api/v1/admin/designers").contentType(MediaType.APPLICATION_JSON)
            .content("""{"name":"홍길동","description":"소개","majorType":"VISUAL"}"""))
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.data.id").value(id.toString()))
            .andExpect(jsonPath("$.data.name").value("홍길동"))
    }

    @Test
    fun `single designer returns data and 200`() {
        val id = UUID.randomUUID()
        val now = Instant.now()
        `when`(service.getDesigner(id)).thenReturn(
            DesignerResponse(id, "홍길동", "소개", DesignerMajorType.VISUAL, createdAt = now, updatedAt = now)
        )
        mvc.perform(get("/api/v1/admin/designers/$id"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.id").value(id.toString()))
            .andExpect(jsonPath("$.data.contacts").isArray)
            .andExpect(jsonPath("$.data.icons").isArray)
        verify(service).getDesigner(id)
    }

    @Test
    fun `single designer returns 404 for unavailable designer`() {
        val id = UUID.randomUUID()
        `when`(service.getDesigner(id)).thenThrow(BusinessException(CommonErrorCode.RESOURCE_NOT_FOUND))
        mvc.perform(get("/api/v1/admin/designers/$id"))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.errorCode").value("COMMON_0004"))
    }

    @Test
    fun `blank request is rejected before service invocation`() {
        mvc.perform(post("/api/v1/admin/designers").contentType(MediaType.APPLICATION_JSON)
            .content("""{"name":" ","description":"","majorType":"VISUAL"}"""))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.errorCode").value("COMMON_0002"))
            .andExpect(jsonPath("$.errors.name").exists())
            .andExpect(jsonPath("$.errors.description").exists())
        verifyNoInteractions(service)
    }

    @Test
    fun `invalid enum and UUID return 400 instead of generic 500`() {
        mvc.perform(post("/api/v1/admin/designers").contentType(MediaType.APPLICATION_JSON)
            .content("""{"name":"name","description":"intro","majorType":"UNKNOWN"}"""))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.errorCode").value("COMMON_0002"))
        mvc.perform(delete("/api/v1/admin/designers/not-a-uuid"))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.errorCode").value("COMMON_0002"))
        verifyNoInteractions(service)
    }

    @Test
    fun `deletion passes authenticated actor and returns no content`() {
        val designerId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        SecurityContextHolder.getContext().authentication = UsernamePasswordAuthenticationToken(
            AuthUser(actorId, UserRole.ADMIN), null, emptyList()
        )
        mvc.perform(delete("/api/v1/admin/designers/$designerId"))
            .andExpect(status().isNoContent)
            .andExpect(content().string(""))
        verify(service).deleteDesigner(designerId, actorId)
    }
}
