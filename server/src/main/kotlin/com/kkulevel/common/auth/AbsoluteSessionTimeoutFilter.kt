package com.kkulevel.common.auth

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.web.filter.OncePerRequestFilter
import java.time.Clock
import java.time.Duration
import java.time.Instant

/**
 * 로그인한 지 [absoluteTimeout]이 지난 세션은 계속 쓰고 있어도 끝내요 (OWASP 세션 관리의 절대 만료).
 * 쓰지 않는 세션의 만료(유휴 만료, `spring.session.timeout`)는 Spring Session이 처리해요.
 *
 * `@Component`로 등록하지 않고 SecurityConfig에서 보안 필터 체인에만 넣어요.
 * 빈으로 등록하면 서블릿 필터로도 한 번 더 돌아요.
 */
class AbsoluteSessionTimeoutFilter(
    private val absoluteTimeout: Duration,
    private val clock: Clock = Clock.systemUTC(),
) : OncePerRequestFilter() {
    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain,
    ) {
        val session = request.getSession(false)
        if (session != null && isExpired(session.creationTime)) {
            // 인증 정보를 읽기 전에 지워서, 보호된 경로라면 토큰이 없는 것처럼 401이 나가요
            session.invalidate()
            SecurityContextHolder.clearContext()
        }
        filterChain.doFilter(request, response)
    }

    private fun isExpired(creationTimeMillis: Long): Boolean =
        Instant.ofEpochMilli(creationTimeMillis).plus(absoluteTimeout).isBefore(clock.instant())
}
