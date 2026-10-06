package com.dc2026.exhibition.designer.domain.exception

import com.dc2026.exhibition.common.exception.ErrorCode
import org.springframework.http.HttpStatus

enum class DesignerErrorCode(
    private val code: String,
    private val status: HttpStatus,
    private val message: String
) : ErrorCode {
    DUPLICATE_DESIGNER("DESIGNER_0001", HttpStatus.CONFLICT, "동일한 이름과 전공의 디자이너가 이미 존재합니다.");

    override fun code() = code
    override fun httpStatus() = status
    override fun message() = message
}
