package com.kkulevel.common.error

import org.slf4j.LoggerFactory
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatusCode
import org.springframework.http.ResponseEntity
import org.springframework.validation.FieldError
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.context.request.WebRequest
import org.springframework.web.method.annotation.HandlerMethodValidationException
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler

/**
 * Controller에서 나온 예외를 모두 `{"error": {"code", "message"}}` 형식으로 바꿔요.
 * Controller 밖(필터)에서 나온 에러는 [ApiErrorController]와 Security 설정이 같은 형식으로 바꿔요.
 */
@RestControllerAdvice
class GlobalExceptionHandler : ResponseEntityExceptionHandler() {
    private val log = LoggerFactory.getLogger(javaClass)

    @ExceptionHandler(ApiException::class)
    fun handleApiException(e: ApiException): ResponseEntity<ErrorResponse> {
        val builder = ResponseEntity.status(e.errorCode.status)
        e.retryAfter?.let { builder.header(HttpHeaders.RETRY_AFTER, retryAfterSeconds(it).toString()) }
        return builder.body(ErrorResponse.of(e.errorCode, e.message ?: e.errorCode.defaultMessage))
    }

    @ExceptionHandler(Exception::class)
    fun handleUnexpected(e: Exception): ResponseEntity<ErrorResponse> {
        log.error("Unhandled exception", e)
        // 500 응답에는 예외 내용과 스택 트레이스를 넣지 않아요
        return ResponseEntity
            .status(ErrorCode.INTERNAL_ERROR.status)
            .body(ErrorResponse.of(ErrorCode.INTERNAL_ERROR))
    }

    /** `@Valid @RequestBody` 검증 실패 */
    override fun handleMethodArgumentNotValid(
        ex: MethodArgumentNotValidException,
        headers: HttpHeaders,
        status: HttpStatusCode,
        request: WebRequest,
    ): ResponseEntity<Any>? {
        val message =
            ex.bindingResult.allErrors.joinToString("; ") { error ->
                if (error is FieldError) {
                    "${toSnakeCase(error.field)}: ${error.defaultMessage}"
                } else {
                    error.defaultMessage ?: "invalid value"
                }
            }
        return ResponseEntity.status(status).body(ErrorResponse.of(ErrorCode.INVALID_REQUEST, message))
    }

    /** `@PathVariable`, `@RequestParam`에 붙인 검증 애너테이션 실패 */
    override fun handleHandlerMethodValidationException(
        ex: HandlerMethodValidationException,
        headers: HttpHeaders,
        status: HttpStatusCode,
        request: WebRequest,
    ): ResponseEntity<Any>? {
        val message =
            ex.parameterValidationResults.joinToString("; ") { result ->
                val name = result.methodParameter.parameterName ?: "parameter"
                val reasons = result.resolvableErrors.joinToString(", ") { it.defaultMessage ?: "invalid value" }
                "${toSnakeCase(name)}: $reasons"
            }
        return ResponseEntity.status(status).body(ErrorResponse.of(ErrorCode.INVALID_REQUEST, message))
    }

    /** 위에서 따로 처리하지 않은 Spring MVC 예외 (JSON 형식 오류, 없는 경로, 허용하지 않는 메서드 등) */
    override fun handleExceptionInternal(
        ex: Exception,
        body: Any?,
        headers: HttpHeaders,
        statusCode: HttpStatusCode,
        request: WebRequest,
    ): ResponseEntity<Any>? {
        val code = ErrorCode.fromStatus(statusCode.value())
        return ResponseEntity
            .status(statusCode)
            .headers(headers)
            .body(ErrorResponse.of(code))
    }

    private fun toSnakeCase(name: String): String = name.replace(CAMEL_BOUNDARY, "$1_$2").lowercase()

    companion object {
        private val CAMEL_BOUNDARY = Regex("([a-z0-9])([A-Z])")
    }
}
