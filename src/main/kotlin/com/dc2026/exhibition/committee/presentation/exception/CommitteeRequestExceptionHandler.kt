package com.dc2026.exhibition.committee.presentation.exception

import com.dc2026.exhibition.common.dto.ErrorResponse
import com.dc2026.exhibition.common.exception.CommonErrorCode
import com.dc2026.exhibition.committee.presentation.controller.CommitteeController
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException

@RestControllerAdvice(assignableTypes = [CommitteeController::class])
@Order(Ordered.HIGHEST_PRECEDENCE)
class CommitteeRequestExceptionHandler {
    @ExceptionHandler(MethodArgumentTypeMismatchException::class)
    fun invalidRequest(): ResponseEntity<ErrorResponse> = ResponseEntity.badRequest().body(ErrorResponse.from(CommonErrorCode.BAD_REQUEST))
}
