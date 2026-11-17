package com.kkulevel.common.auth

import com.kkulevel.common.error.ErrorCode
import com.kkulevel.common.error.ErrorResponse
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.core.AuthenticationException
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException
import org.springframework.security.web.AuthenticationEntryPoint
import org.springframework.security.web.access.AccessDeniedHandler
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper

/** 토큰이 없거나 유효하지 않을 때 401과 우리 에러 형식을 돌려줘요. */
@Component
class ApiAuthenticationEntryPoint(
    private val objectMapper: ObjectMapper,
) : AuthenticationEntryPoint {
    override fun commence(
        request: HttpServletRequest,
        response: HttpServletResponse,
        authException: AuthenticationException,
    ) {
        val message =
            when (authException) {
                is InvalidBearerTokenException -> "invalid or expired token"
                else -> ErrorCode.UNAUTHORIZED.defaultMessage
            }
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
        writeError(response, objectMapper, ErrorResponse.of(ErrorCode.UNAUTHORIZED, message), ErrorCode.UNAUTHORIZED)
    }
}

/** 로그인은 했지만 권한이 없을 때 403과 우리 에러 형식을 돌려줘요. */
@Component
class ApiAccessDeniedHandler(
    private val objectMapper: ObjectMapper,
) : AccessDeniedHandler {
    override fun handle(
        request: HttpServletRequest,
        response: HttpServletResponse,
        accessDeniedException: AccessDeniedException,
    ) {
        writeError(response, objectMapper, ErrorResponse.of(ErrorCode.FORBIDDEN), ErrorCode.FORBIDDEN)
    }
}

private fun writeError(
    response: HttpServletResponse,
    objectMapper: ObjectMapper,
    body: ErrorResponse,
    code: ErrorCode,
) {
    response.status = code.status.value()
    response.contentType = MediaType.APPLICATION_JSON_VALUE
    response.characterEncoding = Charsets.UTF_8.name()
    objectMapper.writeValue(response.outputStream, body)
}
