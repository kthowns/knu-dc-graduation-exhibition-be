package com.dc2026.exhibition.guestbook.domain.exception

import com.dc2026.exhibition.common.exception.ErrorCode
import org.springframework.http.HttpStatus

enum class GuestbookErrorCode : ErrorCode {
    WRITING_CLOSED;
    override fun code() = "GUESTBOOK_0001"
    override fun httpStatus() = HttpStatus.FORBIDDEN
    override fun message() = "방명록 작성 기간이 아닙니다."
}
