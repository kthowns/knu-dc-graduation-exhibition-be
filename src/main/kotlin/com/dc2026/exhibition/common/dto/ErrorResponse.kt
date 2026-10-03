package com.dc2026.exhibition.common.dto

import com.dc2026.exhibition.common.exception.ErrorCode

data class ErrorResponse(
    val errorCode: String,
    val message: String,
    val errors: Map<String, String>
) {
    companion object {
        fun from(
            errorCode: ErrorCode,
            errors: Map<String, String> = mapOf()
        ): ErrorResponse {
            return ErrorResponse(errorCode.code(), errorCode.message(), errors)
        }
    }
}
