package com.dc2026.exhibition.backoffice.presentation.controller

import com.dc2026.exhibition.common.exception.BusinessException
import com.dc2026.exhibition.common.model.AuthUser
import com.dc2026.exhibition.guestbook.application.service.GuestbookService
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.*
import org.springframework.web.servlet.mvc.support.RedirectAttributes
import java.util.UUID

@Controller
@RequestMapping("/admin/guestbooks")
class AdminGuestbookController(private val service: GuestbookService) {
    @ModelAttribute("sections") fun sections() = AdminSection.entries.toList()
    @ModelAttribute("activeSection") fun activeSection() = "guestbooks"
    @ModelAttribute("pageTitle") fun pageTitle() = "방명록"

    @GetMapping
    fun list(@RequestParam(defaultValue = "0") page: Int, model: Model): String {
        model.addAttribute("guestbooks", service.getAdminGuestbooks(page))
        return "admin/guestbooks"
    }

    @PostMapping("/{id}/delete")
    fun delete(@PathVariable id: UUID, @AuthenticationPrincipal actor: AuthUser,
               redirect: RedirectAttributes): String {
        service.delete(id, actor.id)
        redirect.addFlashAttribute("message", "방명록을 삭제했습니다.")
        return "redirect:/admin/guestbooks"
    }

    @ExceptionHandler(BusinessException::class)
    fun error(exception: BusinessException, redirect: RedirectAttributes): String {
        redirect.addFlashAttribute("error", exception.errorCode.message())
        return "redirect:/admin/guestbooks"
    }
}
