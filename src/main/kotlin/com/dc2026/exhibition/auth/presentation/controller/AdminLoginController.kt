package com.dc2026.exhibition.auth.presentation.controller

import com.dc2026.exhibition.auth.application.service.AuthService
import com.dc2026.exhibition.auth.presentation.dto.LoginRequest
import com.dc2026.exhibition.auth.presentation.dto.LoginResponse
import com.dc2026.exhibition.common.dto.ApiResponse
import jakarta.validation.Valid
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController

@RestController
class AdminLoginController(
    private val authService: AuthService
) {
    @PostMapping("/api/v1/auth/login")
    fun adminLogin(
        @RequestBody @Valid loginRequest: LoginRequest
    ): ResponseEntity<ApiResponse<LoginResponse>> {
        val accessToken: String = authService.login(loginRequest.username, loginRequest.password)

        return ApiResponse.ok("관리자 인증에 성공했습니다.", LoginResponse(accessToken))
    }
}