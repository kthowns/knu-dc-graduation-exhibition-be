package com.dc2026.exhibition.backoffice.presentation.controller

import com.dc2026.exhibition.backoffice.application.account.DesignerAccountService
import com.dc2026.exhibition.common.exception.BusinessException
import com.dc2026.exhibition.common.model.AuthUser
import jakarta.validation.Valid
import jakarta.validation.constraints.NotNull
import org.springframework.format.annotation.DateTimeFormat
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.validation.BindingResult
import org.springframework.web.bind.annotation.*
import org.springframework.web.servlet.mvc.support.RedirectAttributes
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.UUID
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import jakarta.servlet.http.HttpServletResponse
import com.dc2026.exhibition.backoffice.application.account.IssuedAccountPassword

@Controller
@RequestMapping("/admin/users")
class AdminAccountController(private val service: DesignerAccountService) {
    @ModelAttribute("sections") fun sections() = AdminSection.entries.toList()
    @ModelAttribute("activeSection") fun activeSection() = "users"
    @GetMapping
    fun list(model: Model): String {
        model.addAttribute("pageTitle", "계정")
        model.addAttribute("accounts", service.getAccounts())
        model.addAttribute("designerOptions", service.getAvailableDesigners())
        if (!model.containsAttribute("form")) model.addAttribute("form", CreateDesignerAccountForm())
        model.addAttribute("kst", ZoneId.of("Asia/Seoul"))
        model.addAttribute("now", java.time.Instant.now())
        return "admin/accounts"
    }

    @PostMapping
    fun create(@Valid @ModelAttribute("form") form: CreateDesignerAccountForm, errors: BindingResult,
               model: Model, response: HttpServletResponse): String {
        if (errors.hasErrors()) return list(model)
        val issued = try {
            service.create(form.username, requireNotNull(form.designerId),
                requireNotNull(form.expiredAt).atZone(ZoneId.of("Asia/Seoul")).toInstant())
        } catch (e: BusinessException) {
            errors.reject("account", e.errorCode.message())
            return list(model)
        }
        return secret(issued, model, response)
    }

    @PostMapping("/{id}/reset-password")
    fun resetPassword(@PathVariable id: UUID, model: Model, response: HttpServletResponse,
                      redirect: RedirectAttributes): String = try {
        secret(service.resetPassword(id), model, response)
    } catch (e: BusinessException) {
        redirect.addFlashAttribute("error", e.errorCode.message())
        "redirect:/admin/users"
    }

    @PostMapping("/{id}/delete")
    fun delete(@PathVariable id: UUID, @AuthenticationPrincipal actor: AuthUser, redirect: RedirectAttributes): String {
        try {
            service.delete(id, actor.id)
            redirect.addFlashAttribute("message", "계정을 삭제했습니다.")
        } catch (e: BusinessException) { redirect.addFlashAttribute("error", e.errorCode.message()) }
        return "redirect:/admin/users"
    }

    private fun secret(issued: IssuedAccountPassword, model: Model, response: HttpServletResponse): String {
        response.setHeader("Cache-Control", "no-store")
        model.addAttribute("pageTitle", "계정 비밀번호")
        model.addAttribute("username", issued.username)
        model.addAttribute("issuedPassword", issued.password)
        return "admin/account-secret"
    }

    @PostMapping("/expiration")
    fun updateAll(@Valid @ModelAttribute form: AccountExpirationForm, errors: BindingResult,
                  @AuthenticationPrincipal actor: AuthUser, redirect: RedirectAttributes) =
        update(null, form, errors, actor, redirect)

    @PostMapping("/{id}/expiration")
    fun updateOne(@PathVariable id: UUID, @Valid @ModelAttribute form: AccountExpirationForm,
                  errors: BindingResult, @AuthenticationPrincipal actor: AuthUser, redirect: RedirectAttributes) =
        update(id, form, errors, actor, redirect)

    private fun update(id: UUID?, form: AccountExpirationForm, errors: BindingResult,
                       actor: AuthUser, redirect: RedirectAttributes): String {
        if (errors.hasErrors()) redirect.addFlashAttribute("error", "만료 시각을 입력해주세요. (KST)")
        else try {
            val expiration = requireNotNull(form.expiredAt).atZone(ZoneId.of("Asia/Seoul")).toInstant()
            val count = service.updateExpiration(id, expiration, actor.id)
            redirect.addFlashAttribute("message", "${count}개 계정의 만료 시각을 저장했습니다.")
        } catch (e: BusinessException) {
            redirect.addFlashAttribute("error", e.errorCode.message())
        }
        return "redirect:/admin/users"
    }
}

data class AccountExpirationForm(
    @field:NotNull @field:DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    var expiredAt: LocalDateTime? = null
)

data class CreateDesignerAccountForm(
    @field:NotBlank @field:Size(max = 255) var username: String = "",
    @field:NotNull var designerId: UUID? = null,
    @field:NotNull @field:DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) var expiredAt: LocalDateTime? = null
)
