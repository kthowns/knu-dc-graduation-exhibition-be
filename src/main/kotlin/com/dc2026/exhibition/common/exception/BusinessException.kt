package com.dc2026.exhibition.common.exception

data class BusinessException(
    val errorCode: ErrorCode
) : RuntimeException(
    errorCode.message()
) {
}