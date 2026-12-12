package com.kkulevel.notify.controller

import com.kkulevel.support.IntegrationTest
import com.kkulevel.support.TestTokens
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.patch
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

@IntegrationTest
class NotificationSettingsControllerTest(
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val jdbcTemplate: JdbcTemplate,
) {
    @BeforeEach
    @AfterEach
    fun cleanUp() {
        jdbcTemplate.update("DELETE FROM notification_settings")
    }

    @Test
    fun `한 번도 바꾸지 않았으면 모두 켜져 있다`() {
        get(USER).andExpect {
            status { isOk() }
            jsonPath("$.submitted") { value(true) }
            jsonPath("$.result") { value(true) }
            jsonPath("$.feedback_request") { value(true) }
            jsonPath("$.friend_request") { value(true) }
        }
        assertThat(rowCount()).isZero()
    }

    @Test
    fun `친구 요청 푸시도 끄고 다시 켤 수 있고 다른 종류는 그대로다`() {
        patch(USER, """{"friend_request": false}""").andExpect {
            status { isOk() }
            jsonPath("$.submitted") { value(true) }
            jsonPath("$.result") { value(true) }
            jsonPath("$.feedback_request") { value(true) }
            jsonPath("$.friend_request") { value(false) }
        }
        get(USER).andExpect { jsonPath("$.friend_request") { value(false) } }

        patch(USER, """{"friend_request": true, "result": false}""").andExpect {
            jsonPath("$.result") { value(false) }
            jsonPath("$.friend_request") { value(true) }
        }
    }

    @Test
    fun `보낸 키만 바꾸고 전체 값을 돌려준다`() {
        patch(USER, """{"result": false}""").andExpect {
            status { isOk() }
            jsonPath("$.submitted") { value(true) }
            jsonPath("$.result") { value(false) }
            jsonPath("$.feedback_request") { value(true) }
            jsonPath("$.friend_request") { value(true) }
        }

        patch(USER, """{"feedback_request": false}""").andExpect {
            jsonPath("$.result") { value(false) }
            jsonPath("$.feedback_request") { value(false) }
        }

        get(USER).andExpect {
            jsonPath("$.submitted") { value(true) }
            jsonPath("$.result") { value(false) }
            jsonPath("$.feedback_request") { value(false) }
        }
    }

    @Test
    fun `처음 바꾸는 요청 두 개가 동시에 와도 한 줄만 생기고 두 변경이 모두 남는다`() {
        val tokens = List(2) { TestTokens.bearer(USER) }
        val bodies = listOf("""{"result": false}""", """{"submitted": false}""")
        val ready = CountDownLatch(2)
        val start = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(2)
        try {
            val results =
                bodies.indices.map { i ->
                    pool.submit<Int> {
                        ready.countDown()
                        start.await()
                        mockMvc
                            .patch("/users/me/notification-settings") {
                                contentType = MediaType.APPLICATION_JSON
                                content = bodies[i]
                                header("Authorization", tokens[i])
                            }.andReturn()
                            .response.status
                    }
                }
            ready.await()
            start.countDown()
            assertThat(results.map { it.get(10, TimeUnit.SECONDS) }).containsOnly(200)
        } finally {
            pool.shutdownNow()
        }

        assertThat(rowCount()).isEqualTo(1)
        get(USER).andExpect {
            jsonPath("$.submitted") { value(false) }
            jsonPath("$.result") { value(false) }
            jsonPath("$.feedback_request") { value(true) }
        }
    }

    @Test
    fun `내 설정만 바뀐다`() {
        patch(USER, """{"submitted": false}""")

        get(OTHER_USER).andExpect { jsonPath("$.submitted") { value(true) } }
    }

    @Test
    fun `아무 키도 보내지 않으면 지금 값을 돌려주고 줄을 만들지 않는다`() {
        patch(USER, "{}").andExpect {
            status { isOk() }
            jsonPath("$.result") { value(true) }
        }
        assertThat(rowCount()).isZero()
    }

    @Test
    fun `값이 true나 false가 아니면 400을 돌려준다`() {
        patch(USER, """{"result": "off"}""").andExpect {
            status { isBadRequest() }
            jsonPath("$.error.code") { value("INVALID_REQUEST") }
        }
    }

    @Test
    fun `토큰 없이 부르면 401을 돌려준다`() {
        mockMvc.get("/users/me/notification-settings").andExpect { status { isUnauthorized() } }
    }

    private fun get(userId: Long): ResultActionsDsl =
        mockMvc.get("/users/me/notification-settings") { header("Authorization", TestTokens.bearer(userId)) }

    private fun patch(
        userId: Long,
        body: String,
    ): ResultActionsDsl =
        mockMvc.patch("/users/me/notification-settings") {
            contentType = MediaType.APPLICATION_JSON
            content = body
            header("Authorization", TestTokens.bearer(userId))
        }

    private fun rowCount(): Int = jdbcTemplate.queryForObject("SELECT count(*) FROM notification_settings", Int::class.java) ?: 0

    companion object {
        private const val USER = 1L
        private const val OTHER_USER = 2L
    }
}
