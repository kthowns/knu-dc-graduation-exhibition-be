package com.dc2026.exhibition.project.domain.exception

import com.dc2026.exhibition.common.exception.ErrorCode
import org.springframework.http.HttpStatus

enum class ProjectErrorCode(private val errorCode: String, private val status: HttpStatus, private val description: String) : ErrorCode {
    DUPLICATE_TITLE("PROJECT_0001", HttpStatus.CONFLICT, "같은 제목의 작품이 이미 있습니다."),
    DUPLICATE_FILE("PROJECT_0002", HttpStatus.CONFLICT, "파일 URL과 순서는 작품 안에서 중복될 수 없습니다."),
    INVALID_VIDEO_URL("PROJECT_0003", HttpStatus.BAD_REQUEST, "올바른 YouTube 영상 링크를 입력해주세요.");
    override fun code() = errorCode
    override fun httpStatus() = status
    override fun message() = description
}
