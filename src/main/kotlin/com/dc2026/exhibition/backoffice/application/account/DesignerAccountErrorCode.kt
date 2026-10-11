package com.dc2026.exhibition.backoffice.application.account

import com.dc2026.exhibition.common.exception.ErrorCode
import org.springframework.http.HttpStatus

enum class DesignerAccountErrorCode : ErrorCode {
    DUPLICATE_ACCOUNT;
    override fun code() = "ACCOUNT_0001"
    override fun httpStatus() = HttpStatus.CONFLICT
    override fun message() = "이미 사용 중인 로그인 ID이거나 계정이 연결된 디자이너입니다."
}
