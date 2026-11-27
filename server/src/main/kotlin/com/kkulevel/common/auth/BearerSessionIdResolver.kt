package com.kkulevel.common.auth

import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.HttpHeaders
import org.springframework.session.web.http.HttpSessionIdResolver
import org.springframework.stereotype.Component

/**
 * 세션 ID를 쿠키 대신 `Authorization: Bearer <세션 ID>` 헤더로 주고받아요.
 * 앱이 원래 Bearer 토큰을 붙이고 있어서 앱 코드를 바꾸지 않아도 돼요. 세션 ID가 곧 `access_token`이에요.
 *
 * - 형식이 맞지 않는 헤더는 세션 ID가 없는 것으로 봐요. 보호된 경로라면 401이 나가요.
 * - 쿠키를 쓰지 않으니 CSRF(브라우저가 쿠키를 자동으로 싣는 공격)가 통하지 않아요.
 */
@Component
class BearerSessionIdResolver : HttpSessionIdResolver {
    override fun resolveSessionIds(request: HttpServletRequest): List<String> {
        val header = request.getHeader(HttpHeaders.AUTHORIZATION) ?: return emptyList()
        val match = BEARER_SESSION_ID.matchEntire(header) ?: return emptyList()
        return listOf(match.groupValues[1])
    }

    /** 요청 중에 새 세션이 생기면 응답 헤더로 알려 줘요. 로그인 API는 바디의 `access_token`에도 넣어요. */
    override fun setSessionId(
        request: HttpServletRequest,
        response: HttpServletResponse,
        sessionId: String,
    ) {
        response.setHeader(AUTH_TOKEN_HEADER, sessionId)
    }

    override fun expireSession(
        request: HttpServletRequest,
        response: HttpServletResponse,
    ) {
        // 쿠키를 쓰지 않아서 응답에서 지울 게 없어요. 세션은 저장소에서 지워요 (SessionTokenService).
    }

    companion object {
        const val AUTH_TOKEN_HEADER = "X-Auth-Token"

        /** `Bearer`는 대소문자를 가리지 않고(RFC 6750), 세션 ID는 Spring Session 기본 형식(UUID)만 받아요. */
        private val BEARER_SESSION_ID =
            Regex("""^Bearer ([0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12})$""", RegexOption.IGNORE_CASE)
    }
}
