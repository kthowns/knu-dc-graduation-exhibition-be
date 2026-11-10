package com.dc2026.exhibition.project

import com.dc2026.exhibition.auth.application.service.BackofficeAccess
import com.dc2026.exhibition.common.exception.BusinessException
import com.dc2026.exhibition.common.exception.CommonErrorCode
import com.dc2026.exhibition.designer.application.repository.DesignerRepository
import com.dc2026.exhibition.designer.domain.entity.Designer
import com.dc2026.exhibition.project.application.repository.HashtagUsageRepository
import com.dc2026.exhibition.project.application.repository.ProjectRepository
import com.dc2026.exhibition.project.application.service.ProjectService
import com.dc2026.exhibition.project.domain.entity.Project
import com.dc2026.exhibition.project.domain.model.ProjectType
import com.dc2026.exhibition.project.presentation.dto.CreateProjectRequest
import com.dc2026.exhibition.project.presentation.dto.UpdateProjectRequest
import com.dc2026.exhibition.project.presentation.dto.ProjectDetailResponse
import org.junit.jupiter.api.Test
import org.mockito.Mockito.*
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ProjectServiceTests {
    private val repository = mock(ProjectRepository::class.java)
    private val designers = mock(DesignerRepository::class.java)
    private val access = mock(BackofficeAccess::class.java)
    private val usage = mock(HashtagUsageRepository::class.java)
    private val service = ProjectService(repository, designers, access, usage)
    private val projectId = UUID.randomUUID()
    private val actorId = UUID.randomUUID()

    @Test fun `delete authorizes the loaded designer before locking and changing the project`() {
        val designer = mock(Designer::class.java)
        val project = mock(Project::class.java)
        val designerId = UUID.randomUUID()
        `when`(designer.id).thenReturn(designerId)
        `when`(project.designer).thenReturn(designer)
        `when`(repository.findDesignerForUpdate(projectId)).thenReturn(designer)
        `when`(repository.findActiveForUpdate(projectId)).thenReturn(project)

        service.delete(projectId, actorId)

        val order = inOrder(access, repository, project)
        order.verify(repository).findDesignerForUpdate(projectId)
        order.verify(access).requireDesigner(designerId)
        order.verify(repository).findActiveForUpdate(projectId)
        order.verify(project).delete(actorId)
        verifyNoInteractions(designers)
    }

    @Test fun `missing designer stops before authorization project lock and writes`() {
        val exception = assertFailsWith<BusinessException> { service.delete(projectId, actorId) }

        assertEquals(CommonErrorCode.RESOURCE_NOT_FOUND, exception.errorCode)
        verify(repository).findDesignerForUpdate(projectId)
        verifyNoMoreInteractions(repository)
        verifyNoInteractions(access, designers, usage)
    }

    @Test fun `project deleted before its lock is acquired stops without writes`() {
        val designer = mock(Designer::class.java)
        `when`(designer.id).thenReturn(UUID.randomUUID())
        `when`(repository.findDesignerForUpdate(projectId)).thenReturn(designer)

        val exception = assertFailsWith<BusinessException> { service.delete(projectId, actorId) }

        assertEquals(CommonErrorCode.RESOURCE_NOT_FOUND, exception.errorCode)
        val order = inOrder(repository)
        order.verify(repository).findDesignerForUpdate(projectId)
        order.verify(repository).findActiveForUpdate(projectId)
        verifyNoMoreInteractions(repository)
        verifyNoInteractions(designers, usage)
    }

    @Test fun `denied owner cannot lock or change the project`() {
        val designer = mock(Designer::class.java)
        val designerId = UUID.randomUUID()
        `when`(designer.id).thenReturn(designerId)
        `when`(repository.findDesignerForUpdate(projectId)).thenReturn(designer)
        doThrow(BusinessException(CommonErrorCode.FORBIDDEN)).`when`(access).requireDesigner(designerId)

        val exception = assertFailsWith<BusinessException> { service.delete(projectId, actorId) }

        assertEquals(CommonErrorCode.FORBIDDEN, exception.errorCode)
        verify(repository).findDesignerForUpdate(projectId)
        verifyNoMoreInteractions(repository)
        verifyNoInteractions(designers, usage)
    }

    @Test fun `backoffice detail query passes owner scope to its data query`() {
        val designerId = UUID.randomUUID()
        val detail = mock(com.dc2026.exhibition.project.presentation.dto.ProjectDetailResponse::class.java)
        `when`(access.queryDesignerId()).thenReturn(designerId)
        `when`(repository.findDetailResponse(projectId, designerId)).thenReturn(detail)

        assertEquals(detail, service.getBackofficeProject(projectId))

        verify(repository).findDetailResponse(projectId, designerId)
        verifyNoMoreInteractions(repository)
        verify(access).queryDesignerId()
        verifyNoMoreInteractions(access)
        verifyNoInteractions(designers, usage)
    }

    @Test fun `unmatched backoffice detail scope returns not found without another query`() {
        val designerId = UUID.randomUUID()
        `when`(access.queryDesignerId()).thenReturn(designerId)

        val exception = assertFailsWith<BusinessException> { service.getBackofficeProject(projectId) }

        assertEquals(CommonErrorCode.RESOURCE_NOT_FOUND, exception.errorCode)
        verify(repository).findDetailResponse(projectId, designerId)
        verifyNoMoreInteractions(repository)
    }

    @Test fun `designer options are scoped in the repository query`() {
        val designerId = UUID.randomUUID()
        `when`(access.queryDesignerId()).thenReturn(designerId)

        assertEquals(emptyList(), service.getDesignerOptions())

        verify(designers).findOptions(designerId)
        verifyNoMoreInteractions(designers)
        verifyNoInteractions(repository, usage)
    }

    @Test fun `create authorizes the loaded designer before saving any project data`() {
        val designer = mock(Designer::class.java)
        val designerId = UUID.randomUUID()
        `when`(designer.id).thenReturn(designerId)
        `when`(designers.findActiveForUpdate(designerId)).thenReturn(designer)
        doThrow(BusinessException(CommonErrorCode.FORBIDDEN)).`when`(access).requireDesigner(designerId)

        assertEquals(CommonErrorCode.FORBIDDEN, assertFailsWith<BusinessException> {
            service.create(CreateProjectRequest(designerId, "Title", ProjectType.VISUAL, emptyList(), "Body"), actorId)
        }.errorCode)

        val order = inOrder(designers, access)
        order.verify(designers).findActiveForUpdate(designerId)
        order.verify(access).requireDesigner(designerId)
        verifyNoInteractions(repository, usage)
    }

    @Test fun `update rejects another owner before loading or changing project data`() {
        val designer = mock(Designer::class.java)
        val designerId = UUID.randomUUID()
        `when`(designer.id).thenReturn(designerId)
        `when`(repository.findDesignerForUpdate(projectId)).thenReturn(designer)
        doThrow(BusinessException(CommonErrorCode.FORBIDDEN)).`when`(access).requireDesigner(designerId)

        assertEquals(CommonErrorCode.FORBIDDEN, assertFailsWith<BusinessException> {
            service.update(projectId, UpdateProjectRequest("Title", ProjectType.VISUAL, emptyList(), "Body"), actorId)
        }.errorCode)

        verify(repository).findDesignerForUpdate(projectId)
        verifyNoMoreInteractions(repository)
        verifyNoInteractions(designers, usage)
    }

    @Test fun `shortcut URL rejects unsafe malformed and oversized values before any write`() {
        val invalidUrls = listOf("javascript:alert(1)", "data:text/html,test", "ftp://example.com",
            "/relative", "https://", "https://user:password@example.com", "https://example.com/has space",
            "https://example.com/" + "a".repeat(255))

        for (url in invalidUrls) {
            assertEquals(CommonErrorCode.BAD_REQUEST, assertFailsWith<BusinessException> {
                service.create(CreateProjectRequest(UUID.randomUUID(), "Title", ProjectType.VISUAL,
                    emptyList(), "Body", url = url), actorId)
            }.errorCode)
            assertEquals(CommonErrorCode.BAD_REQUEST, assertFailsWith<BusinessException> {
                service.update(projectId, UpdateProjectRequest("Title", ProjectType.VISUAL,
                    emptyList(), "Body", url = url), actorId)
            }.errorCode)
        }
        verifyNoInteractions(repository, designers, access, usage)
    }

    @Test fun `update trims a shortcut URL and clears it when blank or omitted`() {
        val designer = mock(Designer::class.java)
        val project = mock(Project::class.java)
        val detail = mock(ProjectDetailResponse::class.java)
        `when`(designer.id).thenReturn(UUID.randomUUID())
        `when`(project.id).thenReturn(projectId)
        `when`(project.designer).thenReturn(designer)
        `when`(repository.findDesignerForUpdate(projectId)).thenReturn(designer)
        `when`(repository.findActiveForUpdate(projectId)).thenReturn(project)
        `when`(repository.findDetailResponse(projectId)).thenReturn(detail)
        val request = UpdateProjectRequest("Title", ProjectType.VISUAL, emptyList(), "Body")
        val maxLengthUrl = "https://example.com/".let { it + "a".repeat(255 - it.length) }

        for ((input, expected) in listOf(" https://example.com/work?q=1#demo " to "https://example.com/work?q=1#demo",
            "http://example.com" to "http://example.com", maxLengthUrl to maxLengthUrl, "   " to null, null to null)) {
            clearInvocations(project)
            assertEquals(detail, service.update(projectId, request.copy(url = input), actorId))
            verify(project).url = expected
        }
    }
}
