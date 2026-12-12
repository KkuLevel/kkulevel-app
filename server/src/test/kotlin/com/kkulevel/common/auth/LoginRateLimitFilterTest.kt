package com.kkulevel.common.auth

import com.kkulevel.common.config.KkulevelProperties
import com.kkulevel.support.IntegrationTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpHeaders
import org.springframework.mock.web.MockFilterChain
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.security.web.FilterChainProxy
import tools.jackson.databind.json.JsonMapper

/** 로그인·회원가입과 이메일·비밀번호 변경 요청 횟수 제한 (CLAUDE.md §6, §10 "로그인 반복 시도 → 429") */
class LoginRateLimitFilterTest {
    private val filter =
        LoginRateLimitFilter(KkulevelProperties.RateLimit(loginPerMinute = LIMIT, maxClients = 2), JsonMapper.builder().build())

    private fun send(
        path: String,
        ip: String = "10.0.0.1",
        method: String = "POST",
    ): MockHttpServletResponse {
        val request = MockHttpServletRequest(method, path).apply { remoteAddr = ip }
        val response = MockHttpServletResponse()
        filter.doFilter(request, response, MockFilterChain())
        return response
    }

    @Test
    fun `같은 IP에서 1분에 정해진 횟수를 넘겨 로그인하면 429와 Retry-After를 준다`() {
        repeat(LIMIT.toInt()) { assertThat(send("/auth/login").status).isEqualTo(200) }

        val blocked = send("/auth/login")
        assertThat(blocked.status).isEqualTo(429)
        // 1분에 3개라 20초마다 하나씩 차요. 남은 시간은 20초보다 조금 짧아서 내림하면 19, 올림하면 20이에요
        assertThat(blocked.getHeader(HttpHeaders.RETRY_AFTER)).isEqualTo("20")
        assertThat(blocked.contentAsString).contains("RATE_LIMITED")
    }

    @Test
    fun `회원가입과 소셜 로그인도 같은 한도를 합쳐서 쓴다`() {
        send("/auth/login")
        send("/auth/signup")
        send("/auth/oauth/kakao")

        assertThat(send("/auth/oauth/google").status).isEqualTo(429)
        assertThat(send("/auth/signup").status).isEqualTo(429)
    }

    @Test
    fun `이메일·비밀번호 변경도 로그인과 같은 한도를 합쳐서 쓴다`() {
        send("/auth/login")
        send("/users/me/password", method = "PUT")
        send("/users/me/email", method = "PUT")

        assertThat(send("/users/me/password", method = "PUT").status).isEqualTo(429)
        assertThat(send("/auth/login").status).isEqualTo(429)
    }

    @Test
    fun `경로를 퍼센트 인코딩해도 디코딩한 경로로 센다`() {
        send("/auth/logi%6e")
        send("/users/me/%70assword", method = "PUT")
        send("/users/me/%65mail", method = "PUT")

        assertThat(send("/auth/%6Fauth/kakao").status).isEqualTo(429)
        assertThat(send("/auth/login").status).isEqualTo(429)
    }

    @Test
    fun `다른 IP는 따로 센다`() {
        repeat(LIMIT.toInt() + 1) { send("/auth/login", ip = "10.0.0.1") }

        assertThat(send("/auth/login", ip = "10.0.0.2").status).isEqualTo(200)
    }

    @Test
    fun `로그인이 아닌 API와 POST가 아닌 요청은 세지 않는다`() {
        repeat(LIMIT.toInt() + 1) {
            assertThat(send("/auth/logout").status).isEqualTo(200)
            assertThat(send("/users/me", method = "GET").status).isEqualTo(200)
            assertThat(send("/auth/login", method = "GET").status).isEqualTo(200)
            assertThat(send("/users/me", method = "PATCH").status).isEqualTo(200)
            assertThat(send("/users/me/password", method = "POST").status).isEqualTo(200)
        }
        assertThat(send("/auth/login").status).isEqualTo(200)
    }

    @Test
    fun `기록하는 IP 수가 넘치면 가장 오래 안 쓴 IP부터 지운다`() {
        repeat(LIMIT.toInt()) { send("/auth/login", ip = "10.0.0.1") }
        send("/auth/login", ip = "10.0.0.2")
        send("/auth/login", ip = "10.0.0.3") // maxClients=2라 10.0.0.1 기록이 지워져요

        assertThat(send("/auth/login", ip = "10.0.0.1").status).isEqualTo(200)
    }

    /** 실제 보안 체인에 들어가 있는지. 공유 컨텍스트를 쓰려고 한도는 바꾸지 않아요 (application-test.yml에서 사실상 꺼 둠) */
    @Nested
    @IntegrationTest
    inner class Wiring(
        @Autowired private val filterChainProxy: FilterChainProxy,
    ) {
        @Test
        fun `보안 필터 체인에 등록돼 있다`() {
            val filters = filterChainProxy.filterChains.flatMap { it.filters }
            assertThat(filters.filterIsInstance<LoginRateLimitFilter>()).hasSize(1)
        }
    }

    private companion object {
        const val LIMIT = 3L
    }
}
