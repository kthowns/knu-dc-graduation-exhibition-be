package com.dc2026.exhibition.commonimage.domain.exception

import com.dc2026.exhibition.common.exception.ErrorCode
import org.springframework.http.HttpStatus

enum class CommonImageErrorCode : ErrorCode {
    CONCURRENT_CHANGE;

    override fun code() = "COMMON_IMAGE_0001"
    override fun httpStatus() = HttpStatus.CONFLICT
    override fun message() = "다른 변경과 충돌했습니다. 목록을 새로고침한 후 다시 시도해주세요."
}
