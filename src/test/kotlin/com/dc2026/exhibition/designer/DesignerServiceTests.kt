package com.dc2026.exhibition.designer

import com.dc2026.exhibition.auth.application.service.BackofficeAccess
import com.dc2026.exhibition.auth.application.service.DesignerAccountDeletion
import com.dc2026.exhibition.common.exception.BusinessException
import com.dc2026.exhibition.common.exception.CommonErrorCode
import org.springframework.context.ApplicationEventPublisher
import com.dc2026.exhibition.designer.application.repository.DesignerRepository
import com.dc2026.exhibition.designer.application.service.DesignerService
import com.dc2026.exhibition.designer.domain.entity.Designer
import com.dc2026.exhibition.designer.application.dto.DesignerDetailResult
import com.dc2026.exhibition.project.application.service.DesignerProjectDeletion
import org.junit.jupiter.api.Test
import org.mockito.Mockito.*
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class DesignerServiceTests {
    private val repository = mock(DesignerRepository::class.java)
    private val projectDeletion = mock(DesignerProjectDeletion::class.java)
    private val accountDeletion = mock(DesignerAccountDeletion::class.java)
    private val access = mock(BackofficeAccess::class.java)
    private val eventPublisher = mock(ApplicationEventPublisher::class.java)
    private val service = DesignerService(repository, projectDeletion, accountDeletion, access, eventPublisher)
    private val designerId = UUID.randomUUID()

    @Test fun `backoffice detail includes ownership in the data query`() {
        val detail = mock(DesignerDetailResult::class.java)
        `when`(access.queryDesignerId()).thenReturn(designerId)
        `when`(repository.findDetailResponse(designerId, designerId)).thenReturn(detail)

        assertEquals(detail, service.getBackofficeDesigner(designerId))

        verify(repository).findDetailResponse(designerId, designerId)
        verifyNoMoreInteractions(repository)
        verify(access).queryDesignerId()
        verifyNoMoreInteractions(access)
    }

    @Test fun `unmatched detail scope returns not found without an authorization lookup`() {
        val otherId = UUID.randomUUID()
        `when`(access.queryDesignerId()).thenReturn(designerId)

        assertEquals(CommonErrorCode.RESOURCE_NOT_FOUND, assertFailsWith<BusinessException> {
            service.getBackofficeDesigner(otherId)
        }.errorCode)
        verify(repository).findDetailResponse(otherId, designerId)
        verifyNoMoreInteractions(repository)
    }

    @Test fun `contact deletion checks the loaded owner before fetching or changing a contact`() {
        val designer = mock(Designer::class.java)
        `when`(designer.id).thenReturn(designerId)
        `when`(repository.findActiveForUpdate(designerId)).thenReturn(designer)
        doThrow(BusinessException(CommonErrorCode.FORBIDDEN)).`when`(access).requireDesigner(designerId)

        assertEquals(CommonErrorCode.FORBIDDEN, assertFailsWith<BusinessException> {
            service.deleteDesignerContact(designerId, UUID.randomUUID(), UUID.randomUUID())
        }.errorCode)
        val order = inOrder(repository, access)
        order.verify(repository).findActiveForUpdate(designerId)
        order.verify(access).requireDesigner(designerId)
        verifyNoMoreInteractions(repository)
        verifyNoInteractions(projectDeletion, accountDeletion)
    }
}
