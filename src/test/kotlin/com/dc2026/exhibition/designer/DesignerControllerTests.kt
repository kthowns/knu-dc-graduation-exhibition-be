package com.dc2026.exhibition.designer

import com.dc2026.exhibition.common.dto.PageResponse
import com.dc2026.exhibition.common.exception.BusinessException
import com.dc2026.exhibition.common.exception.CommonErrorCode
import com.dc2026.exhibition.common.exception.GlobalExceptionHandler
import com.dc2026.exhibition.designer.application.service.DesignerService
import com.dc2026.exhibition.designer.domain.model.DesignerContactType
import com.dc2026.exhibition.designer.domain.model.DesignerIconType
import com.dc2026.exhibition.designer.domain.model.DesignerMajorType
import com.dc2026.exhibition.designer.presentation.controller.DesignerController
import com.dc2026.exhibition.designer.presentation.dto.DesignerContactResponse
import com.dc2026.exhibition.designer.presentation.dto.DesignerIconResponse
import com.dc2026.exhibition.designer.presentation.dto.DesignerSummaryResponse
import com.dc2026.exhibition.designer.presentation.dto.DesignerResponse
import com.dc2026.exhibition.designer.presentation.dto.DesignerDetailResponse
import com.dc2026.exhibition.designer.presentation.exception.DesignerRequestExceptionHandler
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito.*
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.*
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import java.time.Instant
import java.util.UUID

class DesignerControllerTests {
    private val service = mock(DesignerService::class.java)
    private lateinit var mvc: MockMvc

    @BeforeEach
    fun setup() {
        mvc = MockMvcBuilders.standaloneSetup(DesignerController(service))
            .setControllerAdvice(DesignerRequestExceptionHandler(), GlobalExceptionHandler())
            .build()
    }

    @Test
    fun `list returns page data with default pagination`() {
        val detail = designer()
        val response = DesignerSummaryResponse(detail.id, detail.name, detail.englishName, detail.majorType, detail.icons)
        `when`(service.getDesignerSummaries(0, 20, null)).thenReturn(PageResponse(
            content = listOf(response), totalPages = 1, size = 20,
            totalElements = 1L, page = 0, hasNext = false
        ))
        mvc.perform(get("/api/v1/designers"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.content[0].id").value(response.id.toString()))
            .andExpect(jsonPath("$.data.content[0].name").value(response.name))
            .andExpect(jsonPath("$.data.content[0].englishName").value(response.englishName))
            .andExpect(jsonPath("$.data.content[0].majorType").value(response.majorType.name))
            .andExpect(jsonPath("$.data.content[0].icons").isArray)
            .andExpect(jsonPath("$.data.content[0].contacts").doesNotExist())
            .andExpect(jsonPath("$.data.content[0].description").doesNotExist())
            .andExpect(jsonPath("$.data.content[0].createdAt").doesNotExist())
            .andExpect(jsonPath("$.data.content[0].updatedAt").doesNotExist())
            .andExpect(jsonPath("$.data.page").value(0))
        verify(service).getDesignerSummaries(0, 20, null)
    }

    @Test
    fun `list forwards page size and major filter`() {
        `when`(service.getDesignerSummaries(1, 10, DesignerMajorType.INDUSTRIAL)).thenReturn(PageResponse(
            content = emptyList(), totalPages = 1, size = 10,
            totalElements = 0L, page = 1, hasNext = false
        ))
        mvc.perform(get("/api/v1/designers").param("page", "1").param("size", "10").param("majorType", "INDUSTRIAL"))
            .andExpect(status().isOk)
        verify(service).getDesignerSummaries(1, 10, DesignerMajorType.INDUSTRIAL)
    }

    @Test
    fun `list forwards search sorting pagination and major filter together`() {
        `when`(service.getDesignerSummaries(1, 2, DesignerMajorType.VISUAL, "홍", "name,desc"))
            .thenReturn(PageResponse(emptyList(), 2, 2, 3L, 1, false))
        mvc.perform(get("/api/v1/designers").param("page", "1").param("size", "2")
            .param("majorType", "VISUAL").param("keyword", "홍").param("sort", "name,desc"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.totalElements").value(3))
            .andExpect(jsonPath("$.data.totalPages").value(2))
            .andExpect(jsonPath("$.data.hasNext").value(false))
        verify(service).getDesignerSummaries(1, 2, DesignerMajorType.VISUAL, "홍", "name,desc")
    }

    @Test
    fun `single designer returns data and 200`() {
        val base = designer()
        val response = DesignerDetailResponse(base.id, base.name, base.description, base.majorType,
            base.contacts, base.icons, base.createdAt, base.updatedAt, base.englishName)
        `when`(service.getPublicDesigner(response.id)).thenReturn(response)
        mvc.perform(get("/api/v1/designers/${response.id}"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.id").value(response.id.toString()))
            .andExpect(jsonPath("$.data.contacts").isArray)
            .andExpect(jsonPath("$.data.icons").isArray)
            .andExpect(jsonPath("$.data.projects").isArray)
        verify(service).getPublicDesigner(response.id)
    }

    @Test
    fun `single designer returns 404 for unavailable designer`() {
        val id = UUID.randomUUID()
        `when`(service.getPublicDesigner(id)).thenThrow(BusinessException(CommonErrorCode.RESOURCE_NOT_FOUND))
        mvc.perform(get("/api/v1/designers/$id"))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.errorCode").value("COMMON_0004"))
    }

    @Test
    fun `contacts and icons return arrays from new routes`() {
        val designerId = UUID.randomUUID()
        val contactId = UUID.randomUUID()
        val iconId = UUID.randomUUID()
        val now = Instant.now()
        `when`(service.getDesignerContacts(designerId)).thenReturn(listOf(
            DesignerContactResponse(contactId, designerId, DesignerContactType.EMAIL, "test@example.com", now)
        ))
        `when`(service.getDesignerIcons(designerId)).thenReturn(listOf(
            DesignerIconResponse(iconId, designerId, "https://example.com/icon.png", DesignerIconType.BLACK, now)
        ))
        mvc.perform(get("/api/v1/designers/$designerId/contacts"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data[0].id").value(contactId.toString()))
        mvc.perform(get("/api/v1/designers/$designerId/icons"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data[0].id").value(iconId.toString()))
    }

    @Test
    fun `invalid major and UUID return 400`() {
        mvc.perform(get("/api/v1/designers").param("majorType", "UNKNOWN"))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.errorCode").value("COMMON_0002"))
        mvc.perform(get("/api/v1/designers/not-a-uuid"))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.errorCode").value("COMMON_0002"))
        verifyNoInteractions(service)
    }

    private fun designer(): DesignerResponse {
        val now = Instant.now()
        return DesignerResponse(UUID.randomUUID(), "홍길동", "소개", DesignerMajorType.VISUAL,
            createdAt = now, updatedAt = now, englishName = "English Name")
    }
}
