package com.dc2026.exhibition.backoffice

import com.dc2026.exhibition.auth.application.service.BackofficeAccess
import com.dc2026.exhibition.backoffice.infrastructure.query.BackofficeViewCounts
import com.dc2026.exhibition.backoffice.presentation.controller.AdminDesignerController
import com.dc2026.exhibition.backoffice.presentation.controller.AdminProjectController
import com.dc2026.exhibition.backoffice.presentation.controller.AdminProfessorController
import com.dc2026.exhibition.backoffice.presentation.dto.ProjectForm
import com.dc2026.exhibition.designer.application.service.DesignerService
import com.dc2026.exhibition.designer.domain.model.DesignerMajorType
import com.dc2026.exhibition.designer.presentation.dto.DesignerDetailResponse
import com.dc2026.exhibition.designer.presentation.dto.DesignerResponse
import com.dc2026.exhibition.project.application.service.ProjectService
import com.dc2026.exhibition.project.domain.model.ProjectType
import com.dc2026.exhibition.project.presentation.dto.ProjectDetailResponse
import com.dc2026.exhibition.professor.application.service.ProfessorService
import com.dc2026.exhibition.professor.presentation.dto.ProfessorResponse
import org.junit.jupiter.api.Test
import org.mockito.Mockito.*
import org.springframework.ui.ExtendedModelMap
import java.time.Instant
import java.util.UUID
import kotlin.test.assertEquals

class BackofficeReadControllerTests {
    private val designers = mock(DesignerService::class.java)
    private val projects = mock(ProjectService::class.java)
    private val professors = mock(ProfessorService::class.java)
    private val access = mock(BackofficeAccess::class.java)
    private val views = mock(BackofficeViewCounts::class.java)
    private val designerController = AdminDesignerController(designers, access, views)
    private val projectController = AdminProjectController(projects, access, views)
    private val professorController = AdminProfessorController(professors)
    private val designerId = UUID.randomUUID()

    @Test fun `designer edit reuses the authorized detail for rendering the form`() {
        val detail = DesignerDetailResponse(designerId, "Name", "Intro", DesignerMajorType.VISUAL,
            createdAt = Instant.EPOCH, updatedAt = Instant.EPOCH, englishName = "Name")
        `when`(designers.getBackofficeDesigner(designerId)).thenReturn(detail)
        val model = ExtendedModelMap()

        assertEquals("admin/designers/form", designerController.edit(designerId, model))

        assertEquals(detail, model["designer"])
        verify(designers).getBackofficeDesigner(designerId)
        verifyNoMoreInteractions(designers)
        verifyNoInteractions(access, views)
    }

    @Test fun `project edit reuses the authorized detail without a second read or owner lookup`() {
        val owner = DesignerResponse(designerId, "Name", "Intro", DesignerMajorType.VISUAL,
            createdAt = Instant.EPOCH, updatedAt = Instant.EPOCH, englishName = "Name")
        val projectId = UUID.randomUUID()
        val detail = ProjectDetailResponse(projectId, "Title", owner, ProjectType.VISUAL, "Body", 0,
            createdAt = Instant.EPOCH, url = "https://example.com/project")
        `when`(projects.getBackofficeProject(projectId)).thenReturn(detail)
        val model = ExtendedModelMap()

        assertEquals("admin/projects/form", projectController.edit(projectId, model))

        assertEquals(detail, model["project"])
        assertEquals(detail.url, (model["form"] as ProjectForm).url)
        verify(projects).getBackofficeProject(projectId)
        verifyNoMoreInteractions(projects)
        verifyNoInteractions(access, views)
    }

    @Test fun `designer list redirect uses principal scope without fetching management data`() {
        `when`(access.isDesigner()).thenReturn(true)
        `when`(access.queryDesignerId()).thenReturn(designerId)

        assertEquals("redirect:/admin/designers/$designerId",
            designerController.list(0, null, "name,asc", ExtendedModelMap()))

        verifyNoInteractions(designers, views)
    }

    @Test fun `professor edit reuses the detail for rendering the form`() {
        val professorId = UUID.randomUUID()
        val detail = ProfessorResponse(professorId, "Name", "Campus", "Lab",
            createdAt = Instant.EPOCH, priority = 1, profileImageUrl = null,
            primaryMajor = "Design", secondaryMajor = null)
        `when`(professors.getProfessor(professorId)).thenReturn(detail)
        val model = ExtendedModelMap()

        assertEquals("admin/professors/form", professorController.edit(professorId, model))

        assertEquals(detail, model["professor"])
        verify(professors).getProfessor(professorId)
        verifyNoMoreInteractions(professors)
    }
}
