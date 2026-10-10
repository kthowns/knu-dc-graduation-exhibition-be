package com.dc2026.exhibition.project.presentation.exception

import com.dc2026.exhibition.common.dto.ErrorResponse
import com.dc2026.exhibition.common.exception.CommonErrorCode
import com.dc2026.exhibition.project.presentation.controller.ProjectController
import com.dc2026.exhibition.project.presentation.controller.HashtagController
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException

@RestControllerAdvice(assignableTypes = [ProjectController::class, HashtagController::class])
@Order(Ordered.HIGHEST_PRECEDENCE)
class ProjectRequestExceptionHandler {
    @ExceptionHandler(MethodArgumentTypeMismatchException::class)
    fun invalidRequest(): ResponseEntity<ErrorResponse> = ResponseEntity.badRequest().body(ErrorResponse.from(CommonErrorCode.BAD_REQUEST))
}
