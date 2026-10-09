package com.dc2026.exhibition.backoffice.presentation.controller

import com.dc2026.exhibition.backoffice.presentation.dto.CommitteeTeamForm
import com.dc2026.exhibition.backoffice.presentation.dto.CommitteeMemberForm
import com.dc2026.exhibition.committee.application.service.CommitteeService
import com.dc2026.exhibition.committee.domain.model.CommitteeMemberType
import com.dc2026.exhibition.committee.presentation.dto.*
import com.dc2026.exhibition.common.exception.BusinessException
import com.dc2026.exhibition.common.model.AuthUser
import jakarta.validation.Valid
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.validation.BindingResult
import org.springframework.web.bind.annotation.*
import org.springframework.web.servlet.mvc.support.RedirectAttributes
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException
import java.util.UUID

@Controller
@RequestMapping("/admin/committee-teams")
class AdminCommitteeController(private val service: CommitteeService) {
    @ModelAttribute("sections") fun sections() = AdminSection.entries.toList()
    @ModelAttribute("activeSection") fun activeSection() = "committee-teams"
    @ModelAttribute("pageTitle") fun pageTitle() = "운영위원회"
    @ModelAttribute("memberTypes") fun memberTypes() = CommitteeMemberType.entries

    @GetMapping
    fun list(model: Model): String {
        model.addAttribute("teams", service.getTeams())
        return "admin/committee/list"
    }

    @GetMapping("/{id}")
    fun detail(@PathVariable id: UUID, model: Model): String {
        model.addAttribute("team", service.getTeam(id))
        return "admin/committee/detail"
    }

    @PostMapping
    fun createTeam(@Valid @ModelAttribute form: CommitteeTeamForm, errors: BindingResult,
                   redirect: RedirectAttributes): String {
        if (errors.hasErrors()) return invalid(errors, redirect, "/admin/committee-teams")
        val team = service.createTeam(CreateCommitteeTeamRequest(form.name))
        redirect.addFlashAttribute("message", "팀을 등록했습니다.")
        return "redirect:/admin/committee-teams/${team.id}"
    }

    @PostMapping("/{id}")
    fun updateTeam(@PathVariable id: UUID, @Valid @ModelAttribute form: CommitteeTeamForm,
                   errors: BindingResult, redirect: RedirectAttributes): String {
        if (errors.hasErrors()) return invalid(errors, redirect, "/admin/committee-teams/$id")
        service.updateTeam(id, UpdateCommitteeTeamRequest(form.name))
        return saved(id, redirect)
    }

    @PostMapping("/{id}/delete")
    fun deleteTeam(@PathVariable id: UUID, @AuthenticationPrincipal actor: AuthUser,
                   redirect: RedirectAttributes): String {
        service.deleteTeam(id, actor.id)
        redirect.addFlashAttribute("message", "팀과 팀원을 삭제했습니다.")
        return "redirect:/admin/committee-teams"
    }

    @PostMapping("/{id}/members")
    fun createMember(@PathVariable id: UUID, @Valid @ModelAttribute form: CommitteeMemberForm,
                     errors: BindingResult, redirect: RedirectAttributes): String {
        if (errors.hasErrors()) return invalid(errors, redirect, "/admin/committee-teams/$id")
        service.createMember(id, CreateCommitteeMemberRequest(form.name, requireNotNull(form.type)))
        return saved(id, redirect)
    }

    @PostMapping("/{id}/members/{memberId}")
    fun updateMember(@PathVariable id: UUID, @PathVariable memberId: UUID,
                     @Valid @ModelAttribute form: CommitteeMemberForm, errors: BindingResult,
                     redirect: RedirectAttributes): String {
        if (errors.hasErrors()) return invalid(errors, redirect, "/admin/committee-teams/$id")
        service.updateMember(id, memberId, UpdateCommitteeMemberRequest(form.name, requireNotNull(form.type)))
        return saved(id, redirect)
    }

    @PostMapping("/{id}/members/{memberId}/delete")
    fun deleteMember(@PathVariable id: UUID, @PathVariable memberId: UUID,
                     @AuthenticationPrincipal actor: AuthUser, redirect: RedirectAttributes): String {
        service.deleteMember(id, memberId, actor.id)
        redirect.addFlashAttribute("message", "팀원을 삭제했습니다.")
        return "redirect:/admin/committee-teams/$id"
    }

    @ExceptionHandler(BusinessException::class)
    fun error(exception: BusinessException, redirect: RedirectAttributes): String {
        redirect.addFlashAttribute("error", exception.errorCode.message())
        return "redirect:/admin/committee-teams"
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException::class)
    fun invalidRequest(redirect: RedirectAttributes): String {
        redirect.addFlashAttribute("error", "입력값을 확인해주세요.")
        return "redirect:/admin/committee-teams"
    }

    private fun saved(id: UUID, redirect: RedirectAttributes): String {
        redirect.addFlashAttribute("message", "저장했습니다.")
        return "redirect:/admin/committee-teams/$id"
    }
    private fun invalid(errors: BindingResult, redirect: RedirectAttributes, path: String): String {
        redirect.addFlashAttribute("error", errors.allErrors.joinToString(" ") { it.defaultMessage.orEmpty() })
        return "redirect:$path"
    }
}
