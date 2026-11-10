package com.dc2026.exhibition.auth

import com.dc2026.exhibition.auth.application.repository.AdminUserRepository
import com.dc2026.exhibition.auth.application.repository.UserSessionState
import com.dc2026.exhibition.auth.application.service.BackofficeAccess
import com.dc2026.exhibition.auth.domain.model.UserRole
import com.dc2026.exhibition.common.exception.BusinessException
import com.dc2026.exhibition.common.exception.CommonErrorCode
import com.dc2026.exhibition.common.model.AuthUser
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito.*
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.context.SecurityContextHolder
import java.time.Instant
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class BackofficeAccessTests {
    private val users = mock(AdminUserRepository::class.java)
    private val access = BackofficeAccess(users)
    private val designerId = UUID.randomUUID()
    private val userId = UUID.randomUUID()

    @AfterEach fun clearContext() = SecurityContextHolder.clearContext()

    private fun authenticate(role: UserRole, owner: UUID? = null) {
        SecurityContextHolder.getContext().authentication = UsernamePasswordAuthenticationToken.authenticated(
            AuthUser(userId, role, owner), null, listOf(SimpleGrantedAuthority("ROLE_${role.name}"))
        )
    }

    @Test fun `designer query scope comes from principal without loading the account`() {
        authenticate(UserRole.DESIGNER, designerId)

        assertEquals(designerId, access.queryDesignerId())
        assertEquals(designerId, access.scopedDesignerId(null))
        assertEquals(designerId, access.scopedDesignerId(designerId))
        verifyNoInteractions(users)
    }

    @Test fun `admin query scope permits the requested filter without loading the account`() {
        authenticate(UserRole.ADMIN)

        assertNull(access.queryDesignerId())
        assertEquals(designerId, access.scopedDesignerId(designerId))
        verifyNoInteractions(users)
    }

    @Test fun `forged query filter is rejected without an authorization query`() {
        authenticate(UserRole.DESIGNER, designerId)

        assertEquals(CommonErrorCode.FORBIDDEN, assertFailsWith<BusinessException> {
            access.scopedDesignerId(UUID.randomUUID())
        }.errorCode)
        verifyNoInteractions(users)
    }

    @Test fun `designer query without an owner fails closed without loading the account`() {
        authenticate(UserRole.DESIGNER)

        assertFailsWith<BusinessException> { access.queryDesignerId() }
        verifyNoInteractions(users)
    }

    @Test fun `anonymous query fails closed without loading the account`() {
        SecurityContextHolder.clearContext()

        assertFailsWith<BusinessException> { access.queryDesignerId() }
        verifyNoInteractions(users)
    }

    @Test fun `command authorization validates account state and ownership`() {
        authenticate(UserRole.DESIGNER, designerId)
        `when`(users.findSessionState(userId)).thenReturn(
            UserSessionState(UserRole.DESIGNER, Instant.now().plusSeconds(3600), designerId)
        )

        access.requireDesigner(designerId)
        assertEquals(CommonErrorCode.FORBIDDEN, assertFailsWith<BusinessException> {
            access.requireDesigner(UUID.randomUUID())
        }.errorCode)
    }

    @Test fun `expired account cannot execute a command`() {
        authenticate(UserRole.DESIGNER, designerId)
        `when`(users.findSessionState(userId)).thenReturn(
            UserSessionState(UserRole.DESIGNER, Instant.EPOCH, designerId)
        )

        assertFailsWith<BusinessException> { access.requireDesigner(designerId) }
    }
}
