package com.dc2026.exhibition.common.exception

import org.springframework.http.HttpStatus

enum class AuthErrorCode(
    private val code: String,
    private val status: HttpStatus,
    private val message: String
) : ErrorCode {

    AUTHORIZATION_FAILED("AUTH_0001", HttpStatus.UNAUTHORIZED, "인증에 실패했습니다.");

    override fun code(): String {
        return code
    }

    override fun httpStatus(): HttpStatus {
        return status
    }

    override fun message(): String {
        return message
    }
}