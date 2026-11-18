package com.dc2026.exhibition.backoffice.presentation.controller

import com.dc2026.exhibition.auth.application.service.BackofficeAccess
import com.dc2026.exhibition.backoffice.presentation.dto.ImageCdn
import org.springframework.web.bind.annotation.ControllerAdvice
import org.springframework.web.bind.annotation.ModelAttribute

@ControllerAdvice(basePackages = ["com.dc2026.exhibition.backoffice.presentation.controller"])
class BackofficeViewAdvice(private val access: BackofficeAccess, private val imageCdn: ImageCdn) {
    @ModelAttribute("imageCdn") fun imageCdn() = imageCdn
    @ModelAttribute("isDesigner") fun isDesigner() = access.isDesigner()
    @ModelAttribute("isAdmin") fun isAdmin() = access.isAdmin()
}
