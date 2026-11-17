package com.kkulevel.common.auth

import com.kkulevel.support.IntegrationTest
import com.kkulevel.support.TestTokens
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import java.time.Instant

@IntegrationTest
class AuthenticationTest(
    @Autowired private val mockMvc: MockMvc,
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
    fun `유효한 토큰이면 LoginUser로 sub의 user_id를 받는다`() {
        mockMvc
            .get("/test-only/me") {
                header("Authorization", TestTokens.bearer(userId = 42))
            }.andExpect {
                status { isOk() }
                jsonPath("$.user_id") { value(42) }
            }
    }

    @Test
    fun `다른 키로 서명한 토큰은 401을 돌려준다`() {
        val token = TestTokens.create(secret = "another-secret-another-secret-0000")

        expectInvalidToken(token)
    }

    @Test
    fun `만료된 토큰은 401을 돌려준다`() {
        val token = TestTokens.create(expiresAt = Instant.now().minusSeconds(300))

        expectInvalidToken(token)
    }

    @Test
    fun `exp가 없는 토큰은 401을 돌려준다`() {
        val token = TestTokens.create(expiresAt = null)

        expectInvalidToken(token)
    }

    @Test
    fun `sub가 숫자가 아닌 토큰은 401을 돌려준다`() {
        val token = TestTokens.create(subject = "user-1")

        expectInvalidToken(token)
    }

    @Test
    fun `형식이 깨진 토큰은 401을 돌려준다`() {
        expectInvalidToken("not-a-jwt")
    }

    private fun expectInvalidToken(token: String) {
        mockMvc
            .get("/test-only/me") {
                header("Authorization", "Bearer $token")
            }.andExpect {
                status { isUnauthorized() }
                jsonPath("$.error.code") { value("UNAUTHORIZED") }
                jsonPath("$.error.message") { value("invalid or expired token") }
            }
    }
}
