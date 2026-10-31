package com.dc2026.exhibition.backoffice.presentation.controller

import com.dc2026.exhibition.backoffice.presentation.dto.ProjectForm
import com.dc2026.exhibition.backoffice.presentation.dto.ProjectFileForm
import com.dc2026.exhibition.common.exception.BusinessException
import com.dc2026.exhibition.common.model.AuthUser
import com.dc2026.exhibition.project.application.service.ProjectService
import com.dc2026.exhibition.project.domain.model.ProjectType
import com.dc2026.exhibition.project.presentation.dto.*
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.validation.BindException
import org.springframework.validation.BindingResult
import org.springframework.web.bind.annotation.*
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException
import org.springframework.web.servlet.ModelAndView
import org.springframework.web.servlet.mvc.support.RedirectAttributes
import java.util.UUID
import com.dc2026.exhibition.auth.application.service.BackofficeAccess
import com.dc2026.exhibition.backoffice.infrastructure.query.BackofficeViewCounts

@Controller
@RequestMapping("/admin/projects")
class AdminProjectController(private val service: ProjectService, private val access: BackofficeAccess,
                             private val viewCounts: BackofficeViewCounts) {
    @ModelAttribute("sections") fun sections() = if (access.isDesigner()) listOf(AdminSection.DESIGNERS, AdminSection.PROJECTS) else AdminSection.entries.toList()
    @ModelAttribute("activeSection") fun activeSection() = "projects"
    @ModelAttribute("projectTypes") fun projectTypes() = ProjectType.entries

    @GetMapping
    fun list(@RequestParam(defaultValue = "0") page: Int, @RequestParam(required = false) designerId: UUID?,
             @RequestParam(required = false) type: ProjectType?, model: Model): String {
        val scopedId = access.scopedDesignerId(designerId)
        model.addAttribute("pageTitle", "작품")
        val result = service.getProjects(page, 20, scopedId, type)
        model.addAttribute("projects", result)
        model.addAttribute("projectViews", if (access.isAdmin()) viewCounts.findProjectViews(result.content.map { it.id }) else emptyMap<UUID, Long>())
        model.addAttribute("designerOptions", if (access.isDesigner()) emptyList<Any>() else service.getDesignerOptions())
        model.addAttribute("selectedDesigner", scopedId)
        model.addAttribute("selectedType", type)
        return "admin/projects/list"
    }
    @GetMapping("/new")
    fun newProject(model: Model): String {
        model.addAttribute("form", ProjectForm(designerId = if (access.isDesigner()) access.ownDesignerId() else null))
        return formPage(null, model)
    }
    @GetMapping("/{id}")
    fun edit(@PathVariable id: UUID, model: Model): String {
        val project = service.getProject(id)
        access.requireDesigner(project.designer.id)
        model.addAttribute("form", ProjectForm(title = project.title, type = project.type, content = project.content,
            hashtags = project.hashtags.joinToString(", ") { it.hashtagName },
            files = project.files.map { ProjectFileForm(it.fileType, it.priority, it.url) }.toMutableList(),
            thumbnailUrl = project.thumbnailUrl, boothImageUrl = project.boothImageUrl))
        return formPage(id, model)
    }
    @PostMapping
    fun create(@Valid @ModelAttribute("form") form: ProjectForm, errors: BindingResult,
               @AuthenticationPrincipal actor: AuthUser, model: Model, redirect: RedirectAttributes): String {
        if (access.isDesigner()) {
            access.scopedDesignerId(form.designerId)
            form.designerId = access.ownDesignerId()
        }
        if (form.designerId == null) errors.rejectValue("designerId", "required", "디자이너를 선택해주세요.")
        if (errors.hasErrors()) return formPage(null, model)
        val project = try {
            service.create(CreateProjectRequest(requireNotNull(form.designerId), form.title, requireNotNull(form.type),
                files(form), form.content, tags(form), form.thumbnailUrl, form.boothImageUrl), actor.id)
        } catch (exception: BusinessException) {
            errors.reject("project", exception.errorCode.message())
            return formPage(null, model)
        }
        redirect.addFlashAttribute("message", "작품을 등록했습니다.")
        return "redirect:/admin/projects/${project.id}"
    }
    @PostMapping("/{id}")
    fun update(@PathVariable id: UUID, @Valid @ModelAttribute("form") form: ProjectForm, errors: BindingResult,
               @AuthenticationPrincipal actor: AuthUser, model: Model, redirect: RedirectAttributes): String {
        access.requireDesigner(service.getProject(id).designer.id)
        if (errors.hasErrors()) return formPage(id, model)
        try {
            service.update(id, UpdateProjectRequest(form.title, requireNotNull(form.type),
                files(form), form.content, tags(form), form.thumbnailUrl, form.boothImageUrl), actor.id)
        } catch (exception: BusinessException) {
            errors.reject("project", exception.errorCode.message())
            return formPage(id, model)
        }
        redirect.addFlashAttribute("message", "작품을 저장했습니다.")
        return "redirect:/admin/projects/$id"
    }
    @PostMapping("/{id}/delete")
    fun delete(@PathVariable id: UUID, @AuthenticationPrincipal actor: AuthUser, redirect: RedirectAttributes): String {
        service.delete(id, actor.id)
        redirect.addFlashAttribute("message", "작품과 파일·해시태그 연결을 삭제했습니다.")
        return "redirect:/admin/projects"
    }
    private fun files(form: ProjectForm) = form.files.map {
        CreateProjectFileRequest(requireNotNull(it.fileType), it.priority, it.url)
    }
    private fun tags(form: ProjectForm) = form.hashtags.split(',').map { it.trim() }.filter { it.isNotBlank() }
    private fun formPage(id: UUID?, model: Model): String {
        model.addAttribute("pageTitle", if (id == null) "작품 등록" else "작품 수정")
        val project = id?.let(service::getProject)
        if (project != null) access.requireDesigner(project.designer.id)
        val options = if (id != null) emptyList() else if (access.isDesigner())
            service.getDesignerOptions().filter { it.id == access.ownDesignerId() } else service.getDesignerOptions()
        model.addAttribute("project", project)
        model.addAttribute("designerOptions", options)
        return "admin/projects/form"
    }
    @ExceptionHandler(BusinessException::class)
    fun businessError(exception: BusinessException) = errorPage(exception.errorCode.httpStatus(), exception.errorCode.message())
    @ExceptionHandler(BindException::class, MethodArgumentTypeMismatchException::class)
    fun invalidRequest() = errorPage(HttpStatus.BAD_REQUEST, "입력값을 확인해주세요.")
    private fun errorPage(status: HttpStatus, message: String) = ModelAndView("admin/projects/error").apply {
        setStatus(status)
        addObject("pageTitle", "작품 관리 오류")
        addObject("activeSection", "projects")
        addObject("sections", sections())
        addObject("isDesigner", access.isDesigner())
        addObject("error", message)
    }
}
