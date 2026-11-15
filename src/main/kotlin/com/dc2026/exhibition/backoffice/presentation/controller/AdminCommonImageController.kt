package com.dc2026.exhibition.backoffice.presentation.controller

import com.dc2026.exhibition.common.exception.BusinessException
import com.dc2026.exhibition.common.model.AuthUser
import com.dc2026.exhibition.commonimage.application.service.CommonImageService
import com.dc2026.exhibition.commonimage.domain.model.CommonImageType
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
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
import org.springframework.dao.PessimisticLockingFailureException
import org.springframework.dao.QueryTimeoutException

data class CommonImageForm(
    @field:NotBlank @field:Size(max = 255) var name: String = "",
    @field:NotBlank var url: String = "",
    @field:NotNull var type: CommonImageType? = CommonImageType.MAKING_PROCESS
)

@Controller
@RequestMapping("/admin/common-images")
class AdminCommonImageController(private val service: CommonImageService) {
    @ModelAttribute("sections") fun sections() = AdminSection.entries.toList()
    @ModelAttribute("activeSection") fun activeSection() = "common-images"
    @ModelAttribute("types") fun types() = CommonImageType.entries
    @ModelAttribute("form") fun form() = CommonImageForm()

    @GetMapping
    fun list(@RequestParam(defaultValue = "MAKING_PROCESS") type: CommonImageType,
             @RequestParam(defaultValue = "0") page: Int, model: Model): String {
        model.addAttribute("pageTitle", "공용 이미지")
        model.addAttribute("type", type)
        model.addAttribute("images", service.list(type, page, 20))
        return "admin/common-images/list"
    }

    @GetMapping("/new")
    fun newImage(@RequestParam(defaultValue = "MAKING_PROCESS") type: CommonImageType, model: Model): String {
        model.addAttribute("form", CommonImageForm(type = type))
        return formPage(null, model)
    }

    @GetMapping("/{id}")
    fun edit(@PathVariable id: UUID, model: Model): String {
        val image = service.get(id)
        model.addAttribute("form", CommonImageForm(image.name, image.url, image.type))
        return formPage(id, model)
    }

    @PostMapping
    fun create(@Valid @ModelAttribute("form") form: CommonImageForm, errors: BindingResult, model: Model): String {
        if (errors.hasErrors()) return formPage(null, model)
        val type = requireNotNull(form.type)
        service.create(form.name, form.url, type)
        return "redirect:/admin/common-images/new?type=$type"
    }

    @PostMapping("/{id}")
    fun update(@PathVariable id: UUID, @Valid @ModelAttribute("form") form: CommonImageForm,
               errors: BindingResult, model: Model, redirect: RedirectAttributes): String {
        if (errors.hasErrors()) return formPage(id, model)
        service.update(id, form.name, form.url, requireNotNull(form.type))
        redirect.addFlashAttribute("message", "이미지를 저장했습니다.")
        return "redirect:/admin/common-images/$id"
    }

    @PostMapping("/{id}/delete")
    fun delete(@PathVariable id: UUID, @AuthenticationPrincipal actor: AuthUser): String {
        val type = service.get(id).type
        service.delete(id, actor.id)
        return "redirect:/admin/common-images?type=$type"
    }

    @PostMapping("/{id}/move")
    fun move(@PathVariable id: UUID, @RequestParam direction: String): String {
        val (type, page) = service.move(id, direction)
        return "redirect:/admin/common-images?type=$type&page=$page"
    }

    private fun formPage(id: UUID?, model: Model): String {
        model.addAttribute("pageTitle", if (id == null) "공용 이미지 등록" else "공용 이미지 수정")
        model.addAttribute("image", id?.let(service::get))
        return "admin/common-images/form"
    }

    @ExceptionHandler(BusinessException::class)
    fun businessError(exception: BusinessException) = errorPage(exception.errorCode.httpStatus(), exception.errorCode.message())
    @ExceptionHandler(PessimisticLockingFailureException::class, QueryTimeoutException::class)
    fun busy() = errorPage(HttpStatus.CONFLICT, "다른 변경이 진행 중입니다. 잠시 후 다시 시도해주세요.")
    @ExceptionHandler(BindException::class, MethodArgumentTypeMismatchException::class)
    fun invalidRequest() = errorPage(HttpStatus.BAD_REQUEST, "입력값을 확인해주세요.")
    private fun errorPage(status: HttpStatus, message: String) = ModelAndView("admin/common-images/error").apply {
        setStatus(status)
        addObject("pageTitle", "공용 이미지 관리 오류")
        addObject("activeSection", "common-images")
        addObject("sections", sections())
        addObject("error", message)
    }
}
