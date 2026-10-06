package com.dc2026.exhibition.designer.presentation.exception

import com.dc2026.exhibition.common.dto.ErrorResponse
import com.dc2026.exhibition.common.exception.CommonErrorCode
import com.dc2026.exhibition.designer.presentation.controller.AdminDesignerController
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.web.bind.MissingServletRequestParameterException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException

@RestControllerAdvice(assignableTypes = [AdminDesignerController::class])
@Order(Ordered.HIGHEST_PRECEDENCE)
class DesignerRequestExceptionHandler {
    @ExceptionHandler(
        HttpMessageNotReadableException::class,
        MethodArgumentTypeMismatchException::class,
        MissingServletRequestParameterException::class
    )
    fun handleInvalidRequest(e: Exception): ResponseEntity<ErrorResponse> =
        ResponseEntity.badRequest().body(ErrorResponse.from(CommonErrorCode.BAD_REQUEST))
}
