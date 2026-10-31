package com.dc2026.exhibition.backoffice.presentation.controller

import com.dc2026.exhibition.auth.application.service.BackofficeAccess
import org.springframework.web.bind.annotation.ControllerAdvice
import org.springframework.web.bind.annotation.ModelAttribute

@ControllerAdvice(basePackages = ["com.dc2026.exhibition.backoffice.presentation.controller"])
class BackofficeViewAdvice(private val access: BackofficeAccess) {
    @ModelAttribute("isDesigner") fun isDesigner() = access.isDesigner()
    @ModelAttribute("isAdmin") fun isAdmin() = access.isAdmin()
}
