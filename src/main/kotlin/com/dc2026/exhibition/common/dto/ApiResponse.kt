package com.dc2026.exhibition.common.dto

import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity

data class ApiResponse<T>(
    val message: String,
    val data: T? = null
) {
    companion object {
        private const val DEFAULT_SUCCESS_MESSAGE = "요청 성공"

        fun <T> ok(
            message: String = DEFAULT_SUCCESS_MESSAGE,
            data: T? = null
        ): ResponseEntity<ApiResponse<T>> {
            return ResponseEntity.ok(ApiResponse(message, data))
        }

        fun <T> created(
            message: String = DEFAULT_SUCCESS_MESSAGE,
            data: T? = null
        ): ResponseEntity<ApiResponse<T>> {
            return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(message, data))
        }
    }
}
