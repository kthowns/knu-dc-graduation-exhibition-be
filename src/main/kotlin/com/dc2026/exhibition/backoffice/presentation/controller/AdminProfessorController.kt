package com.dc2026.exhibition.backoffice.presentation.controller

import com.dc2026.exhibition.backoffice.presentation.dto.ProfessorForm
import com.dc2026.exhibition.backoffice.presentation.dto.ProfessorContactForm
import com.dc2026.exhibition.common.exception.BusinessException
import com.dc2026.exhibition.common.model.AuthUser
import com.dc2026.exhibition.professor.application.service.ProfessorService
import com.dc2026.exhibition.professor.domain.model.ProfessorContactType
import com.dc2026.exhibition.professor.domain.model.ProfessorMajorType
import com.dc2026.exhibition.professor.presentation.dto.*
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
@RequestMapping("/admin/professors")
class AdminProfessorController(private val service: ProfessorService) {
    @ModelAttribute("sections") fun sections() = AdminSection.entries.toList()
    @ModelAttribute("activeSection") fun activeSection() = "professors"
    @ModelAttribute("contactTypes") fun contactTypes() = ProfessorContactType.entries
    @ModelAttribute("majorTypes") fun majorTypes() = ProfessorMajorType.entries
    // Bind into an existing form so enum conversion errors keep a non-null target.
    @ModelAttribute("form") fun professorForm() = ProfessorForm()

    @GetMapping
    fun list(@RequestParam(defaultValue = "0") page: Int,
             @RequestParam(required = false) campus: String?, model: Model): String {
        model.addAttribute("pageTitle", "교수")
        model.addAttribute("professors", service.getProfessors(page, 20, campus))
        model.addAttribute("campus", campus)
        return "admin/professors/list"
    }
    @GetMapping("/new")
    fun newProfessor(model: Model): String {
        model.addAttribute("form", ProfessorForm())
        return formPage(null, model)
    }
    @GetMapping("/{id}")
    fun edit(@PathVariable id: UUID, model: Model): String {
        val professor = service.getProfessor(id)
        model.addAttribute("form", ProfessorForm(professor.name, professor.campus, professor.labAddress, professor.profileImageUrl.orEmpty(), professor.majorType))
        return formPage(id, model)
    }
    @PostMapping
    fun create(@Valid @ModelAttribute("form") form: ProfessorForm, errors: BindingResult,
               model: Model, redirect: RedirectAttributes): String {
        if (errors.hasErrors()) return formPage(null, model)
        val professor = service.create(CreateProfessorRequest(form.name, form.campus, form.labAddress, form.profileImageUrl, form.majorType))
        redirect.addFlashAttribute("message", "교수를 등록했습니다. 연락처를 추가할 수 있습니다.")
        return "redirect:/admin/professors/${professor.id}"
    }
    @PostMapping("/{id}")
    fun update(@PathVariable id: UUID, @Valid @ModelAttribute("form") form: ProfessorForm,
               errors: BindingResult, model: Model, redirect: RedirectAttributes): String {
        if (errors.hasErrors()) return formPage(id, model)
        service.update(id, UpdateProfessorRequest(form.name, form.campus, form.labAddress, form.profileImageUrl, form.majorType))
        redirect.addFlashAttribute("message", "교수 정보를 저장했습니다.")
        return "redirect:/admin/professors/$id"
    }
    @PostMapping("/{id}/delete")
    fun delete(@PathVariable id: UUID, @AuthenticationPrincipal actor: AuthUser, redirect: RedirectAttributes): String {
        service.delete(id, actor.id)
        redirect.addFlashAttribute("message", "교수와 연락처를 삭제했습니다.")
        return "redirect:/admin/professors"
    }
    @PostMapping("/{id}/move")
    fun move(@PathVariable id: UUID, @RequestParam(defaultValue = "") direction: String, redirect: RedirectAttributes): String {
        val page = service.move(id, direction)
        redirect.addFlashAttribute("message", "표시 순서를 저장했습니다.")
        return "redirect:/admin/professors?page=$page"
    }
    @PostMapping("/{id}/contacts")
    fun createContact(@PathVariable id: UUID, @Valid @ModelAttribute form: ProfessorContactForm,
                      errors: BindingResult, redirect: RedirectAttributes): String = changeContact(id, errors, redirect) {
        service.createContact(id, CreateProfessorContactRequest(requireNotNull(form.contactType), form.contactValue))
    }
    @PostMapping("/{id}/contacts/{contactId}")
    fun updateContact(@PathVariable id: UUID, @PathVariable contactId: UUID,
                      @Valid @ModelAttribute form: ProfessorContactForm,
                      errors: BindingResult, redirect: RedirectAttributes): String = changeContact(id, errors, redirect) {
        service.updateContact(id, contactId, UpdateProfessorContactRequest(requireNotNull(form.contactType), form.contactValue))
    }
    @PostMapping("/{id}/contacts/{contactId}/delete")
    fun deleteContact(@PathVariable id: UUID, @PathVariable contactId: UUID,
                      @AuthenticationPrincipal actor: AuthUser, redirect: RedirectAttributes): String {
        service.deleteContact(id, contactId, actor.id)
        redirect.addFlashAttribute("message", "연락처를 삭제했습니다.")
        return "redirect:/admin/professors/$id"
    }
    private fun changeContact(id: UUID, errors: BindingResult, redirect: RedirectAttributes, action: () -> Any): String {
        if (errors.hasErrors()) redirect.addFlashAttribute("error", errors.allErrors.joinToString(" ") { it.defaultMessage.orEmpty() })
        else try {
            action()
            redirect.addFlashAttribute("message", "연락처를 저장했습니다.")
        } catch (exception: BusinessException) {
            redirect.addFlashAttribute("error", exception.errorCode.message())
        }
        return "redirect:/admin/professors/$id"
    }
    private fun formPage(id: UUID?, model: Model): String {
        model.addAttribute("pageTitle", if (id == null) "교수 등록" else "교수 수정")
        model.addAttribute("professor", id?.let(service::getProfessor))
        return "admin/professors/form"
    }
    @ExceptionHandler(BusinessException::class)
    fun businessError(exception: BusinessException) = errorPage(exception.errorCode.httpStatus(), exception.errorCode.message())
    @ExceptionHandler(BindException::class, MethodArgumentTypeMismatchException::class)
    fun invalidRequest() = errorPage(HttpStatus.BAD_REQUEST, "입력값을 확인해주세요.")
    private fun errorPage(status: HttpStatus, message: String) = ModelAndView("admin/professors/error").apply {
        setStatus(status)
        addObject("pageTitle", "교수 관리 오류")
        addObject("activeSection", "professors")
        addObject("sections", sections())
        addObject("error", message)
    }
}
