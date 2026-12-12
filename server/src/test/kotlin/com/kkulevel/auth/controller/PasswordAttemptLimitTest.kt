package com.kkulevel.auth.controller

import com.kkulevel.support.IntegrationTest
import com.kkulevel.support.TestClock
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.put
import org.springframework.test.web.servlet.request.RequestPostProcessor
import tools.jackson.databind.ObjectMapper
import java.time.Duration
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

/** 이메일·비밀번호 변경에서 계정마다 지금 비밀번호 틀린 횟수 제한 (#315). 기본값은 15분 안에 5번, 잠금 15분 */
@IntegrationTest
class PasswordAttemptLimitTest(
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val objectMapper: ObjectMapper,
) {
    @AfterEach
    fun resetClock() = TestClock.reset()

    @Test
    fun `지금 비밀번호를 한도만큼 틀리면 그 뒤로는 IP를 바꿔도 맞는 비밀번호까지 429다`() {
        TestClock.freeze()
        val token = signup(newEmail())

        // 요청마다 IP를 바꿔도 계정으로 세요. 이메일 변경과 비밀번호 변경은 합쳐서 세요
        repeat(MAX_FAILURES) { index ->
            val wrong =
                if (index % 2 == 0) {
                    changePassword(token, WRONG_PASSWORD, ip = nextIp())
                } else {
                    changeEmail(token, WRONG_PASSWORD, ip = nextIp())
                }
            wrong.andExpect {
                status { isBadRequest() }
                jsonPath("$.error.code") { value("AUTH_WRONG_PASSWORD") }
            }
        }

        val blocked =
            changePassword(token, PASSWORD, ip = nextIp())
                .andExpect {
                    status { isTooManyRequests() }
                    jsonPath("$.error.code") { value("RATE_LIMITED") }
                }.andReturn()
                .response
        assertThat(blocked.getHeader(HttpHeaders.RETRY_AFTER)).isEqualTo(LOCK.seconds.toString())
        changeEmail(token, PASSWORD, ip = nextIp()).andExpect {
            status { isTooManyRequests() }
            jsonPath("$.error.code") { value("RATE_LIMITED") }
        }
        changePassword(token, WRONG_PASSWORD, ip = nextIp()).andExpect { status { isTooManyRequests() } }
    }

    @Test
    fun `Retry-After는 남은 잠금 시간을 초 단위로 올림한 값이다`() {
        TestClock.freeze()
        val token = signup(newEmail())
        repeat(MAX_FAILURES) { changePassword(token, WRONG_PASSWORD).andExpect { status { isBadRequest() } } }

        // 15분 잠금에서 90.5초가 지나 809.5초 남았어요
        TestClock.advance(Duration.ofMillis(90_500))
        changePassword(token, PASSWORD).andExpect {
            status { isTooManyRequests() }
            header { string(HttpHeaders.RETRY_AFTER, "810") }
        }
    }

    @Test
    fun `잠금 시간이 지나면 맞는 비밀번호로 다시 바꿀 수 있다`() {
        val token = signup(newEmail())
        repeat(MAX_FAILURES) { changePassword(token, WRONG_PASSWORD).andExpect { status { isBadRequest() } } }

        TestClock.advance(LOCK.minusSeconds(1))
        changePassword(token, PASSWORD).andExpect { status { isTooManyRequests() } }

        TestClock.advance(Duration.ofSeconds(1))
        changePassword(token, PASSWORD).andExpect { status { isNoContent() } }
    }

    @Test
    fun `맞는 비밀번호로 바꾸면 틀린 횟수를 처음부터 다시 센다`() {
        val token = signup(newEmail())
        repeat(MAX_FAILURES - 1) { changeEmail(token, WRONG_PASSWORD).andExpect { status { isBadRequest() } } }
        changePassword(token, PASSWORD, newPassword = NEW_PASSWORD).andExpect { status { isNoContent() } }

        // 초기화하지 않았다면 여기서 한도를 넘어 잠겨요
        repeat(MAX_FAILURES - 1) {
            changePassword(token, WRONG_PASSWORD).andExpect {
                status { isBadRequest() }
                jsonPath("$.error.code") { value("AUTH_WRONG_PASSWORD") }
            }
        }
        changeEmail(token, NEW_PASSWORD).andExpect { status { isOk() } }
    }

    @Test
    fun `한 계정이 잠겨도 다른 계정은 그대로 바꿀 수 있다`() {
        val locked = signup(newEmail())
        val other = signup(newEmail())
        repeat(MAX_FAILURES) { changePassword(locked, WRONG_PASSWORD).andExpect { status { isBadRequest() } } }
        changePassword(locked, PASSWORD).andExpect { status { isTooManyRequests() } }

        changePassword(other, WRONG_PASSWORD).andExpect {
            status { isBadRequest() }
            jsonPath("$.error.code") { value("AUTH_WRONG_PASSWORD") }
        }
        changePassword(other, PASSWORD).andExpect { status { isNoContent() } }
    }

    private fun newEmail() = "attempt-${UUID.randomUUID()}@example.com"

    // 요청마다 다른 IP예요. 계정별 제한이 IP와 상관없이 걸리는지 봐요
    private fun nextIp(): String = "10.31.5.${IP_SUFFIX.incrementAndGet() % 250 + 1}"

    private fun from(ip: String) =
        RequestPostProcessor { request ->
            request.remoteAddr = ip
            request
        }

    /** 이메일로 가입하고 `Bearer <access_token>`을 돌려줘요. */
    private fun signup(email: String): String {
        val response =
            mockMvc
                .post("/auth/signup") {
                    contentType = MediaType.APPLICATION_JSON
                    content =
                        objectMapper.writeValueAsString(
                            mapOf("email" to email, "password" to PASSWORD, "nickname" to "꾸밈초보", "terms_agreed" to true),
                        )
                }.andExpect { status { isCreated() } }
                .andReturn()
                .response
        return "Bearer ${objectMapper.readTree(response.contentAsString)["access_token"].asString()}"
    }

    private fun changePassword(
        bearer: String,
        currentPassword: String,
        newPassword: String = NEW_PASSWORD,
        ip: String = nextIp(),
    ): ResultActionsDsl =
        mockMvc.put("/users/me/password") {
            header("Authorization", bearer)
            with(from(ip))
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("current_password" to currentPassword, "new_password" to newPassword))
        }

    private fun changeEmail(
        bearer: String,
        currentPassword: String,
        ip: String = nextIp(),
    ): ResultActionsDsl =
        mockMvc.put("/users/me/email") {
            header("Authorization", bearer)
            with(from(ip))
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("email" to newEmail(), "current_password" to currentPassword))
        }

    private companion object {
        const val PASSWORD = "password-1234"
        const val NEW_PASSWORD = "new-password-5678"
        const val WRONG_PASSWORD = "wrong-password"
        const val MAX_FAILURES = 5
        val LOCK: Duration = Duration.ofMinutes(15)
        val IP_SUFFIX = AtomicInteger()
    }
}
