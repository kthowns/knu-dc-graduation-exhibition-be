package com.dc2026.exhibition.backoffice.presentation.controller

import com.dc2026.exhibition.common.exception.BusinessException
import com.dc2026.exhibition.common.model.AuthUser
import com.dc2026.exhibition.designer.application.service.DesignerService
import com.dc2026.exhibition.designer.domain.model.DesignerContactType
import com.dc2026.exhibition.designer.domain.model.DesignerIconType
import com.dc2026.exhibition.designer.domain.model.DesignerMajorType
import com.dc2026.exhibition.designer.presentation.dto.*
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
import jakarta.validation.constraints.Pattern
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.validation.BindingResult
import org.springframework.validation.BindException
import org.springframework.http.HttpStatus
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException
import org.springframework.web.servlet.ModelAndView
import org.springframework.web.bind.annotation.*
import org.springframework.web.servlet.mvc.support.RedirectAttributes
import java.util.UUID
import com.dc2026.exhibition.auth.application.service.BackofficeAccess
import com.dc2026.exhibition.backoffice.infrastructure.query.BackofficeViewCounts

@Controller
@RequestMapping("/admin/designers")
class AdminDesignerController(private val designers: DesignerService, private val access: BackofficeAccess,
                              private val viewCounts: BackofficeViewCounts) {
    @ModelAttribute("sections") fun sections() = if (access.isDesigner()) listOf(AdminSection.DESIGNERS, AdminSection.PROJECTS) else AdminSection.entries.toList()
    @ModelAttribute("activeSection") fun activeSection() = "designers"
    @ModelAttribute("majorTypes") fun majorTypes() = DesignerMajorType.entries
    @ModelAttribute("contactTypes") fun contactTypes() = DesignerContactType.entries
    @ModelAttribute("iconTypes") fun iconTypes() = DesignerIconType.entries

    @GetMapping
    fun list(@RequestParam(defaultValue = "0") page: Int,
             @RequestParam(required = false) majorType: DesignerMajorType?,
             @RequestParam(defaultValue = "createdAt,asc") sort: String, model: Model): String {
        if (access.isDesigner()) return "redirect:/admin/designers/${access.queryDesignerId()}"
        model.addAttribute("pageTitle", "디자이너")
        val result = designers.getDesigners(page, 20, majorType, sort)
        model.addAttribute("designers", result)
        model.addAttribute("designerViews", viewCounts.findDesignerViews(result.content.map { it.id }))
        model.addAttribute("majorType", majorType)
        model.addAttribute("sort", sort)
        return "admin/designers/list"
    }

    @GetMapping("/new")
    fun newDesigner(model: Model): String {
        access.requireAdmin()
        model.addAttribute("form", DesignerForm())
        return formPage(null, model)
    }

    @GetMapping("/{id}")
    fun edit(@PathVariable id: UUID, model: Model): String {
        val designer = designers.getBackofficeDesigner(id)
        model.addAttribute("form", DesignerForm(designer.name, designer.description, designer.majorType, designer.englishName))
        return formPage(id, model, designer)
    }

    @PostMapping
    fun create(@Valid @ModelAttribute("form") form: DesignerForm, errors: BindingResult,
               model: Model, redirect: RedirectAttributes): String {
        access.requireAdmin()
        if (errors.hasErrors()) return formPage(null, model)
        val designer = try {
            designers.createDesigner(CreateDesignerRequest(form.name, form.description, requireNotNull(form.majorType), form.englishName))
        } catch (exception: BusinessException) {
            if (exception.errorCode == com.dc2026.exhibition.common.exception.CommonErrorCode.FORBIDDEN) throw exception
            errors.reject("designer", exception.errorCode.message())
            return formPage(null, model)
        }
        redirect.addFlashAttribute("message", "디자이너를 등록했습니다. 연락처와 이미지를 추가할 수 있습니다.")
        return "redirect:/admin/designers/${designer.id}"
    }

    @PostMapping("/{id}")
    fun update(@PathVariable id: UUID, @Valid @ModelAttribute("form") form: DesignerForm,
               errors: BindingResult, model: Model, redirect: RedirectAttributes): String {
        if (errors.hasErrors()) return formPage(id, model)
        try {
            designers.updateDesigner(id, UpdateDesignerRequest(form.name, form.description, requireNotNull(form.majorType), form.englishName))
        } catch (exception: BusinessException) {
            if (exception.errorCode == com.dc2026.exhibition.common.exception.CommonErrorCode.FORBIDDEN) throw exception
            errors.reject("designer", exception.errorCode.message())
            return formPage(id, model)
        }
        redirect.addFlashAttribute("message", "디자이너 정보를 저장했습니다.")
        return "redirect:/admin/designers/$id"
    }

    @PostMapping("/{id}/delete")
    fun delete(@PathVariable id: UUID, @AuthenticationPrincipal actor: AuthUser,
               redirect: RedirectAttributes): String {
        designers.deleteDesigner(id, actor.id)
        redirect.addFlashAttribute("message", "디자이너와 하위 데이터를 삭제했습니다.")
        return "redirect:/admin/designers"
    }

    @PostMapping("/{id}/contacts")
    fun createContact(@PathVariable id: UUID, @Valid @ModelAttribute form: DesignerContactForm,
                      errors: BindingResult, redirect: RedirectAttributes): String = childChange(id, errors, redirect) {
        designers.createDesignerContact(id, CreateDesignerContactRequest(requireNotNull(form.type), form.content, form.url))
    }

    @PostMapping("/{id}/contacts/{contactId}")
    fun updateContact(@PathVariable id: UUID, @PathVariable contactId: UUID,
                      @Valid @ModelAttribute form: DesignerContactForm,
                      errors: BindingResult, redirect: RedirectAttributes): String = childChange(id, errors, redirect) {
        designers.updateDesignerContact(id, contactId, UpdateDesignerContactRequest(requireNotNull(form.type), form.content, form.url))
    }

    @PostMapping("/{id}/contacts/{contactId}/delete")
    fun deleteContact(@PathVariable id: UUID, @PathVariable contactId: UUID,
                      @AuthenticationPrincipal actor: AuthUser, redirect: RedirectAttributes): String {
        designers.deleteDesignerContact(id, contactId, actor.id)
        redirect.addFlashAttribute("message", "연락처를 삭제했습니다.")
        return "redirect:/admin/designers/$id"
    }

    @PostMapping("/{id}/icons")
    fun createIcon(@PathVariable id: UUID, @Valid @ModelAttribute form: DesignerIconForm,
                   errors: BindingResult, redirect: RedirectAttributes): String = childChange(id, errors, redirect) {
        designers.createDesignerIcon(id, CreateDesignerIconRequest(form.url, requireNotNull(form.type)))
    }

    @PostMapping("/{id}/icons/{iconId}")
    fun updateIcon(@PathVariable id: UUID, @PathVariable iconId: UUID,
                   @Valid @ModelAttribute form: DesignerIconForm,
                   errors: BindingResult, redirect: RedirectAttributes): String = childChange(id, errors, redirect) {
        designers.updateDesignerIcon(id, iconId, UpdateDesignerIconRequest(form.url, requireNotNull(form.type)))
    }

    @PostMapping("/{id}/icons/{iconId}/delete")
    fun deleteIcon(@PathVariable id: UUID, @PathVariable iconId: UUID,
                   @AuthenticationPrincipal actor: AuthUser, redirect: RedirectAttributes): String {
        designers.deleteDesignerIcon(id, iconId, actor.id)
        redirect.addFlashAttribute("message", "이미지를 삭제했습니다.")
        return "redirect:/admin/designers/$id"
    }

    private fun formPage(id: UUID?, model: Model, loadedDesigner: DesignerDetailResponse? = null): String {
        if (id == null) access.requireAdmin()
        model.addAttribute("pageTitle", if (id == null) "디자이너 등록" else "디자이너 수정")
        model.addAttribute("designer", loadedDesigner ?: id?.let(designers::getBackofficeDesigner))
        return "admin/designers/form"
    }

    private fun childChange(id: UUID, errors: BindingResult, redirect: RedirectAttributes, change: () -> Any): String {
        if (errors.hasErrors()) {
            access.requireDesigner(id)
            redirect.addFlashAttribute("error", errors.allErrors.joinToString(" ") { it.defaultMessage.orEmpty() })
        } else {
            try {
                change()
                redirect.addFlashAttribute("message", "저장했습니다.")
            } catch (exception: BusinessException) {
                if (exception.errorCode == com.dc2026.exhibition.common.exception.CommonErrorCode.FORBIDDEN) throw exception
                redirect.addFlashAttribute("error", exception.errorCode.message())
            }
        }
        return "redirect:/admin/designers/$id"
    }

    @ExceptionHandler(BusinessException::class)
    fun businessError(exception: BusinessException): ModelAndView = errorPage(
        exception.errorCode.httpStatus(), exception.errorCode.message()
    )

    @ExceptionHandler(BindException::class, MethodArgumentTypeMismatchException::class)
    fun invalidRequest(): ModelAndView = errorPage(HttpStatus.BAD_REQUEST, "입력값을 확인해주세요.")

    private fun errorPage(status: HttpStatus, message: String) = ModelAndView("admin/designers/error").apply {
        setStatus(status)
        addObject("pageTitle", "디자이너 관리 오류")
        addObject("activeSection", "designers")
        addObject("sections", sections())
        addObject("isDesigner", access.isDesigner())
        addObject("error", message)
    }
}

data class DesignerForm(
    @field:NotBlank(message = "이름을 입력해주세요.")
    @field:Size(max = 255, message = "이름은 255자 이하로 입력해주세요.") var name: String = "",
    @field:NotBlank(message = "설명을 입력해주세요.")
    @field:Size(max = 300, message = "소개는 300자 이하로 입력해주세요.") var description: String = "",
    @field:NotNull(message = "전공을 선택해주세요.") var majorType: DesignerMajorType? = null,
    @field:NotBlank(message = "영문 이름을 입력해주세요.")
    @field:Size(max = 64, message = "영문 이름은 64자 이하로 입력해주세요.") var englishName: String = ""
)

data class DesignerContactForm(
    @field:NotNull(message = "연락처 종류를 선택해주세요.") var type: DesignerContactType? = null,
    @field:NotBlank(message = "연락처 내용을 입력해주세요.")
    @field:Size(max = 255, message = "연락처는 255자 이하로 입력해주세요.") var content: String = "",
    @field:Size(max = 255, message = "URL은 255자 이하로 입력해주세요.") var url: String? = null
)

data class DesignerIconForm(
    @field:NotNull(message = "이미지 종류를 선택해주세요.") var type: DesignerIconType? = null,
    @field:NotBlank(message = "이미지를 업로드해주세요.")
    @field:Size(max = 255, message = "이미지 URL은 255자 이하로 입력해주세요.")
    @field:Pattern(regexp = "(?:/api/images/[^\\s]+|https?://[^\\s]+)", message = "올바른 이미지 URL을 입력해주세요.")
    var url: String = ""
)
