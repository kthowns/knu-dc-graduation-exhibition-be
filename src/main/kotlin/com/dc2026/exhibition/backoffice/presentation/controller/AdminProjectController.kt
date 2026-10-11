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

@Controller
@RequestMapping("/admin/projects")
class AdminProjectController(private val service: ProjectService) {
    @ModelAttribute("sections") fun sections() = AdminSection.entries.toList()
    @ModelAttribute("activeSection") fun activeSection() = "projects"
    @ModelAttribute("projectTypes") fun projectTypes() = ProjectType.entries

    @GetMapping
    fun list(@RequestParam(defaultValue = "0") page: Int, @RequestParam(required = false) designerId: UUID?,
             @RequestParam(required = false) type: ProjectType?, model: Model): String {
        model.addAttribute("pageTitle", "작품")
        model.addAttribute("projects", service.getProjects(page, 20, designerId, type))
        model.addAttribute("designerOptions", service.getDesignerOptions())
        model.addAttribute("selectedDesigner", designerId)
        model.addAttribute("selectedType", type)
        return "admin/projects/list"
    }
    @GetMapping("/new")
    fun newProject(model: Model): String {
        model.addAttribute("form", ProjectForm())
        return formPage(null, model)
    }
    @GetMapping("/{id}")
    fun edit(@PathVariable id: UUID, model: Model): String {
        val project = service.getProject(id)
        model.addAttribute("form", ProjectForm(title = project.title, type = project.type, content = project.content,
            hashtags = project.hashtags.joinToString(", ") { it.hashtagName },
            files = project.files.map { ProjectFileForm(it.fileType, it.priority, it.url) }.toMutableList(),
            thumbnailUrl = project.thumbnailUrl))
        return formPage(id, model)
    }
    @PostMapping
    fun create(@Valid @ModelAttribute("form") form: ProjectForm, errors: BindingResult,
               @AuthenticationPrincipal actor: AuthUser, model: Model, redirect: RedirectAttributes): String {
        if (form.designerId == null) errors.rejectValue("designerId", "required", "디자이너를 선택해주세요.")
        if (errors.hasErrors()) return formPage(null, model)
        val project = try {
            service.create(CreateProjectRequest(requireNotNull(form.designerId), form.title, requireNotNull(form.type),
                files(form), form.content, tags(form), form.thumbnailUrl), actor.id)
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
        if (errors.hasErrors()) return formPage(id, model)
        try {
            service.update(id, UpdateProjectRequest(form.title, requireNotNull(form.type),
                files(form), form.content, tags(form), form.thumbnailUrl), actor.id)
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
        model.addAttribute("project", id?.let(service::getProject))
        model.addAttribute("designerOptions", if (id == null) service.getDesignerOptions() else emptyList<Any>())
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
        addObject("error", message)
    }
}
