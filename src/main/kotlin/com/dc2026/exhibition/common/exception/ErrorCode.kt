package com.dc2026.exhibition.common.exception

import org.springframework.http.HttpStatus

interface ErrorCode {
    fun code(): String

    fun httpStatus(): HttpStatus

    fun message(): String
}