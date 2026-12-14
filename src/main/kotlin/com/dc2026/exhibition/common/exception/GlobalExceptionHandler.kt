package com.dc2026.exhibition.common.exception

import com.dc2026.exhibition.common.dto.ErrorResponse
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import org.springframework.http.ResponseEntity
import org.springframework.validation.FieldError
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.HttpRequestMethodNotSupportedException
import org.springframework.web.servlet.resource.NoResourceFoundException


@RestControllerAdvice
class GlobalExceptionHandler {
    @ExceptionHandler(NoResourceFoundException::class)
    fun resourceNotFound(): ResponseEntity<ErrorResponse> {
        val code = CommonErrorCode.RESOURCE_NOT_FOUND
        return ResponseEntity.status(code.httpStatus()).body(ErrorResponse.from(code))
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException::class)
    fun methodNotAllowed(): ResponseEntity<ErrorResponse> =
        ResponseEntity.status(405).body(ErrorResponse.from(CommonErrorCode.METHOD_NOT_ALLOWED))
    private val log: Logger = LoggerFactory.getLogger(this::class.java)

    @ExceptionHandler(BusinessException::class)
    fun handleBusinessException(e: BusinessException): ResponseEntity<ErrorResponse> {
        val errorCode: ErrorCode = e.errorCode

        log.error(
            "Business Exception Status : {}, Code : {}, Message : {}",
            errorCode.httpStatus(), errorCode.code(), errorCode.message()
        )

        return ResponseEntity.status(errorCode.httpStatus()).body(ErrorResponse.from(errorCode))
    }

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handleMethodArgumentNotValidException(
        e: MethodArgumentNotValidException
    ): ResponseEntity<ErrorResponse> {
        val fieldErrors: List<FieldError> = e.bindingResult.fieldErrors
        val errorMap: Map<String, String> = fieldErrors
            .associate { it.field to (it.defaultMessage ?: "잘못된 입력 값 입니다.") }

        log.error(
            "MethodArgumentNotValidException Errors : {}, Message : {}",
            errorMap, e.message
        )

        return ResponseEntity.badRequest().body(
            ErrorResponse.from(
                CommonErrorCode.BAD_REQUEST,
                errorMap
            )
        );
    }


    @ExceptionHandler(Exception::class)
    fun handleMethodArgumentNotValidException(
        e: Exception
    ): ResponseEntity<ErrorResponse> {
        val code = CommonErrorCode.INTERNAL_SERVER_ERROR

        log.error(
            "Exception Message : {}",
            e.message
        )

        return ResponseEntity.status(code.httpStatus()).body(
            ErrorResponse.from(code)
        );
    }
}
