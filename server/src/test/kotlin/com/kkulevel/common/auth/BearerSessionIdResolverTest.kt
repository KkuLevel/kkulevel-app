package com.kkulevel.common.auth

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse

class BearerSessionIdResolverTest {
    private val resolver = BearerSessionIdResolver()
    private val sessionId = "3f2504e0-4f89-41d3-9a0c-0305e82c3301"

    private fun requestWith(authorization: String?) =
        MockHttpServletRequest().apply { authorization?.let { addHeader("Authorization", it) } }

    @Test
    fun `Bearer 헤더에서 세션 ID를 꺼낸다`() {
        assertThat(resolver.resolveSessionIds(requestWith("Bearer $sessionId"))).containsExactly(sessionId)
    }

    @Test
    fun `Bearer는 대소문자를 가리지 않는다`() {
        assertThat(resolver.resolveSessionIds(requestWith("bearer $sessionId"))).containsExactly(sessionId)
    }

    @Test
    fun `헤더가 없으면 세션 ID가 없다`() {
        assertThat(resolver.resolveSessionIds(requestWith(null))).isEmpty()
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "Bearer",
            "Bearer ",
            "Basic dXNlcjpwYXNz",
            "Bearer not-a-uuid",
            "Bearer a b",
            "Bearer  3f2504e0-4f89-41d3-9a0c-0305e82c3301",
        ],
    )
    fun `형식이 다르면 세션 ID가 없다`(header: String) {
        assertThat(resolver.resolveSessionIds(requestWith(header))).isEmpty()
    }

    @Test
    fun `새 세션 ID는 쿠키가 아니라 X-Auth-Token 헤더로 알려 준다`() {
        val response = MockHttpServletResponse()

        resolver.setSessionId(MockHttpServletRequest(), response, sessionId)

        assertThat(response.getHeader("X-Auth-Token")).isEqualTo(sessionId)
        assertThat(response.cookies).isEmpty()
    }
}
