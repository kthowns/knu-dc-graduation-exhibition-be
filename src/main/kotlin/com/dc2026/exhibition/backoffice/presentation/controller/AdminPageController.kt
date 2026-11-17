package com.dc2026.exhibition.backoffice.presentation.controller

import org.springframework.security.core.Authentication
import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ModelAttribute
import org.springframework.web.bind.annotation.RequestMapping
import com.dc2026.exhibition.auth.application.service.BackofficeAccess
import com.dc2026.exhibition.backoffice.application.service.DashboardStatisticsService

@Controller
@RequestMapping("/admin")
class AdminPageController(private val access: BackofficeAccess, private val statistics: DashboardStatisticsService) {
    @ModelAttribute("sections")
    fun sections() = if (access.isDesigner()) listOf(AdminSection.DESIGNERS, AdminSection.PROJECTS) else AdminSection.entries.toList()

    @GetMapping("/login")
    fun login(authentication: Authentication?): String {
        if (authentication?.isAuthenticated == true &&
            authentication.authorities.any { it.authority in setOf("ROLE_ADMIN", "ROLE_DESIGNER") }) return "redirect:/admin"
        return "admin/login"
    }

    @GetMapping("", "/")
    fun dashboard(model: Model): String {
        model.addAttribute("pageTitle", "운영 대시보드")
        model.addAttribute("activeSection", "dashboard")
        val counts = statistics.find()
        model.addAttribute("statistics", counts)
        model.addAttribute("unreadReportCount", counts["reports"]?.firstOrNull()?.count ?: 0L)
        return "admin/dashboard"
    }

}

enum class AdminSection(
    val path: String, val title: String, val description: String
) {
    DESIGNERS("designers", "디자이너", "디자이너 소개, 연락처와 아이콘을 관리합니다."),
    PROJECTS("projects", "작품", "작품 정보, 파일과 해시태그 연결을 관리합니다."),
    PROFESSORS("professors", "교수", "교수 정보, 연구실과 연락처를 관리합니다."),
    COMMON_IMAGES("common-images", "공용 이미지", "제작과정과 전경 이미지를 관리합니다."),
    GUESTBOOKS("guestbooks", "방명록", "방문자가 남긴 메시지를 관리합니다."),
    COMMITTEE("committee-teams", "운영위원회", "위원회 팀과 팀원을 관리합니다."),
    USERS("users", "계정", "디자이너 계정의 만료 시각을 관리합니다."),
    REPORTS("reports", "문의사항", "문의사항과 버그 리포트를 확인합니다.")
}
