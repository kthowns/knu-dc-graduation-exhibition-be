package com.dc2026.exhibition.auth.presentation.dto

import jakarta.validation.constraints.NotBlank

data class LoginRequest(
    @NotBlank(message = "사용자 계정을 입력해주세요.")
    val username: String,

    @NotBlank(message = "비밀번호를 입력해주세요.")
    val password: String
)
