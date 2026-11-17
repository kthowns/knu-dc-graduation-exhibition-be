package com.dc2026.exhibition.backoffice.presentation.controller

import com.dc2026.exhibition.backoffice.application.service.SupportReportService
import com.dc2026.exhibition.common.dto.ApiResponse
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.validation.BindingResult
import org.springframework.web.bind.annotation.*
import org.springframework.web.servlet.mvc.support.RedirectAttributes
import java.util.UUID

class SupportReportForm {
    @field:NotBlank(message = "내용을 입력해주세요.")
    @field:Size(max = 5000, message = "내용은 5,000자 이하로 입력해주세요.")
    var content: String = ""
}

@Controller
@RequestMapping("/admin/reports")
class AdminSupportReportController(private val service: SupportReportService) {
    @ModelAttribute("sections") fun sections() = AdminSection.entries.toList()
    @ModelAttribute("activeSection") fun activeSection() = "reports"
    @ModelAttribute("pageTitle") fun pageTitle() = "문의사항"

    @PostMapping
    @ResponseBody
    fun submit(@Valid @ModelAttribute form: SupportReportForm, errors: BindingResult): ResponseEntity<ApiResponse<Unit>> {
        if (errors.hasErrors()) return ResponseEntity.badRequest().body(ApiResponse(
            errors.allErrors.joinToString(" ") { it.defaultMessage.orEmpty() }))
        service.submit(form.content)
        return ApiResponse.created(message = "리포트를 제출했습니다. 알려주셔서 감사합니다.")
    }

    @GetMapping
    fun list(@RequestParam(defaultValue = "0") page: Int, @RequestParam(required = false) checked: Boolean?, model: Model): String {
        model.addAttribute("reports", service.list(page, checked))
        model.addAttribute("checked", checked)
        return "admin/reports"
    }

    @PostMapping("/{id}/check")
    fun markChecked(@PathVariable id: UUID, @RequestParam(defaultValue = "0") page: Int,
                    @RequestParam(required = false) checked: Boolean?, redirect: RedirectAttributes): String {
        service.markChecked(id)
        redirect.addFlashAttribute("message", "확인 완료로 처리했습니다.")
        redirect.addAttribute("page", page.coerceAtLeast(0))
        if (checked != null) redirect.addAttribute("checked", checked)
        return "redirect:/admin/reports"
    }
}
