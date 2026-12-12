package com.kkulevel.common.error

import jakarta.servlet.RequestDispatcher
import jakarta.servlet.http.HttpServletRequest
import org.springframework.boot.webmvc.error.ErrorController
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/**
 * Controller에 닿기 전에 난 에러(필터 예외 등)는 서블릿 컨테이너가 `/error`로 보내요.
 * Spring Boot 기본 에러 응답 대신 우리 형식으로 돌려줘요.
 */
@RestController
class ApiErrorController : ErrorController {
    @RequestMapping("/error")
    fun error(request: HttpServletRequest): ResponseEntity<ErrorResponse> {
        val status = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE) as? Int ?: 500
        val code = ErrorCode.fromStatus(status)
        return ResponseEntity.status(status).body(ErrorResponse.of(code))
    }
}
