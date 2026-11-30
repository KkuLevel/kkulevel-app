package com.kkulevel.common.auth

import com.kkulevel.support.IntegrationTest
import com.kkulevel.support.TestTokens
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import java.time.Duration
import java.time.Instant
import java.util.UUID

@IntegrationTest
class AuthenticationTest(
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val sessions: SessionTokenService,
    @Autowired private val jdbcTemplate: JdbcTemplate,
) {
    @Test
    fun `토큰 없이 보호된 경로를 부르면 401과 에러 형식을 돌려준다`() {
        mockMvc.get("/test-only/me").andExpect {
            status { isUnauthorized() }
            header { string("WWW-Authenticate", "Bearer") }
            jsonPath("$.error.code") { value("UNAUTHORIZED") }
            jsonPath("$.error.message") { value("authentication required") }
        }
    }

    @Test
    fun `유효한 세션이면 LoginUser로 user_id를 받는다`() {
        mockMvc
            .get("/test-only/me") {
                header("Authorization", TestTokens.bearer(userId = 42))
            }.andExpect {
                status { isOk() }
                jsonPath("$.user_id") { value(42) }
            }
    }

    @Test
    fun `인증된 응답에 세션 쿠키를 내보내지 않는다`() {
        mockMvc
            .get("/test-only/me") {
                header("Authorization", TestTokens.bearer())
            }.andExpect {
                status { isOk() }
                header { doesNotExist("Set-Cookie") }
            }
    }

    @Test
    fun `세션을 만들 때마다 새 ID가 나온다`() {
        assertThat(sessions.issue(7)).isNotEqualTo(sessions.issue(7))
    }

    @Test
    fun `없는 세션 ID는 401을 돌려준다`() {
        expectInvalidToken("Bearer ${UUID.randomUUID()}")
    }

    @ParameterizedTest
    @ValueSource(strings = ["Bearer", "Bearer not-a-session-id", "Basic dXNlcjpwYXNz", "Bearer a b"])
    fun `형식이 깨진 Authorization 헤더는 401을 돌려준다`(header: String) {
        expectInvalidToken(header)
    }

    @Test
    fun `14일 동안 쓰지 않은 세션은 401을 돌려준다`() {
        val sessionId = sessions.issue(1)
        val lastAccess = Instant.now().minus(Duration.ofDays(15)).toEpochMilli()
        jdbcTemplate.update(
            "UPDATE spring_session SET last_access_time = ?, expiry_time = ? WHERE session_id = ?",
            lastAccess,
            lastAccess + Duration.ofDays(14).toMillis(),
            sessionId,
        )

        expectInvalidToken("Bearer $sessionId")
    }

    @Test
    fun `로그인한 지 30일이 지난 세션은 계속 쓰고 있어도 401을 돌려준다`() {
        val sessionId = sessions.issue(1)
        jdbcTemplate.update(
            "UPDATE spring_session SET creation_time = ? WHERE session_id = ?",
            Instant.now().minus(Duration.ofDays(31)).toEpochMilli(),
            sessionId,
        )

        expectInvalidToken("Bearer $sessionId")
        assertThat(sessionCount(sessionId)).isZero()
    }

    @Test
    fun `폐기한 세션은 401을 돌려주고 다른 세션은 그대로 쓴다`() {
        val revoked = sessions.issue(3)
        val other = sessions.issue(3)

        sessions.revoke(revoked)

        expectInvalidToken("Bearer $revoked")
        mockMvc.get("/test-only/me") { header("Authorization", "Bearer $other") }.andExpect { status { isOk() } }
    }

    @Test
    fun `사용자의 모든 세션을 지우면 그 사용자 세션만 전부 401을 돌려준다`() {
        val first = sessions.issue(5)
        val second = sessions.issue(5)
        val otherUser = sessions.issue(6)

        sessions.revokeAll(5)

        expectInvalidToken("Bearer $first")
        expectInvalidToken("Bearer $second")
        mockMvc.get("/test-only/me") { header("Authorization", "Bearer $otherUser") }.andExpect { status { isOk() } }
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "/auth/logout",
            "/auth",
            "/auth/login-extra",
            "/auth/login/other",
            "/auth/signup-extra",
            "/auth/signup/other",
            "/auth/oauth2",
        ],
    )
    fun `로그인 경로 밖의 auth API는 인증이 필요하다`(path: String) {
        mockMvc.post(path).andExpect {
            status { isUnauthorized() }
        }
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "/auth/login",
            "/auth/signup",
            "/auth/oauth",
            "/auth/oauth/kakao",
            "/auth/login?from=app",
            "/auth/signup?from=app",
        ],
    )
    fun `이메일과 소셜 로그인 및 회원가입은 토큰 없이 열려 있다`(path: String) {
        // 바디가 없거나(400) 경로가 없어도(404) 401만 아니면 인증 없이 통과한 거예요
        val status =
            mockMvc
                .post(path)
                .andReturn()
                .response.status
        assertThat(status).isNotEqualTo(401)
    }

    private fun expectInvalidToken(authorization: String) {
        mockMvc
            .get("/test-only/me") {
                header("Authorization", authorization)
            }.andExpect {
                status { isUnauthorized() }
                jsonPath("$.error.code") { value("UNAUTHORIZED") }
                jsonPath("$.error.message") { value("invalid or expired token") }
            }
    }

    private fun sessionCount(sessionId: String): Int =
        jdbcTemplate.queryForObject("SELECT count(*) FROM spring_session WHERE session_id = ?", Int::class.java, sessionId)!!
}
