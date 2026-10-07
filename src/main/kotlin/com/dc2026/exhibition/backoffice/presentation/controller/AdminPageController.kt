package com.dc2026.exhibition.backoffice.presentation.controller

import org.springframework.security.core.Authentication
import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ModelAttribute
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping

@Controller
@RequestMapping("/admin")
class AdminPageController {
    @ModelAttribute("sections")
    fun sections() = AdminSection.entries.toList()

    @GetMapping("/login")
    fun login(authentication: Authentication?): String {
        if (authentication?.isAuthenticated == true &&
            authentication.authorities.any { it.authority == "ROLE_ADMIN" }) return "redirect:/admin"
        return "admin/login"
    }

    @GetMapping("", "/")
    fun dashboard(model: Model): String {
        model.addAttribute("pageTitle", "운영 대시보드")
        model.addAttribute("activeSection", "dashboard")
        return "admin/dashboard"
    }

    @GetMapping("/{section:designers|projects|hashtags|professors|guestbooks|committee-teams|users}")
    fun section(@PathVariable section: String, model: Model): String {
        val current = AdminSection.entries.first { it.path == section }
        model.addAttribute("pageTitle", current.title)
        model.addAttribute("activeSection", current.path)
        model.addAttribute("section", current)
        return "admin/section"
    }
}

enum class AdminSection(
    val path: String, val title: String, val description: String, val columns: List<String>
) {
    DESIGNERS("designers", "디자이너", "디자이너 소개, 연락처와 아이콘을 관리합니다.", listOf("이름", "전공", "연락처 · 아이콘", "관리")),
    PROJECTS("projects", "작품", "작품 정보, 파일과 해시태그 연결을 관리합니다.", listOf("작품명", "유형", "디자이너", "파일 · 해시태그", "관리")),
    HASHTAGS("hashtags", "해시태그", "작품을 분류하는 해시태그를 관리합니다.", listOf("이름", "사용 횟수", "관리")),
    PROFESSORS("professors", "교수", "교수 정보, 연구실과 연락처를 관리합니다.", listOf("이름", "캠퍼스", "연구실", "연락처", "관리")),
    GUESTBOOKS("guestbooks", "방명록", "방문자가 남긴 메시지를 관리합니다.", listOf("작성자", "내용", "작성일", "관리")),
    COMMITTEE("committee-teams", "운영위원회", "위원회 팀과 팀원을 관리합니다.", listOf("팀 이름", "팀원", "관리")),
    USERS("users", "관리자 계정", "관리자 계정과 접근 권한을 관리합니다.", listOf("계정", "권한", "상태", "관리"))
}
