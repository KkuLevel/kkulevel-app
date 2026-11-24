package com.kkulevel.notify.controller

import com.kkulevel.support.IntegrationTest
import com.kkulevel.support.TestTokens
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.post

@IntegrationTest
class DeviceControllerTest(
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val jdbcTemplate: JdbcTemplate,
) {
    @AfterEach
    fun cleanUp() {
        jdbcTemplate.update("DELETE FROM device_tokens")
    }

    @Test
    fun `토큰을 등록하면 204를 돌려주고 저장한다`() {
        register(USER, TOKEN, "android").andExpect { status { isNoContent() } }

        assertThat(rows()).containsExactly(Row(USER, TOKEN, "android"))
    }

    @Test
    fun `같은 토큰을 다시 등록하면 한 줄만 남고 플랫폼이 갱신된다`() {
        register(USER, TOKEN, "android")
        register(USER, TOKEN, "ios").andExpect { status { isNoContent() } }

        assertThat(rows()).containsExactly(Row(USER, TOKEN, "ios"))
    }

    @Test
    fun `다른 사용자의 토큰을 등록하면 에러 없이 지금 사용자에게 옮긴다`() {
        register(OTHER_USER, TOKEN, "ios")

        register(USER, TOKEN, "ios").andExpect { status { isNoContent() } }

        assertThat(rows()).containsExactly(Row(USER, TOKEN, "ios"))
    }

    @Test
    fun `한 사용자가 기기를 여러 개 등록할 수 있다`() {
        register(USER, TOKEN, "android")
        register(USER, "$TOKEN-tablet", "ios")

        assertThat(rows()).hasSize(2)
    }

    @Test
    fun `잘못된 플랫폼이나 빈 토큰은 400을 돌려준다`() {
        register(USER, TOKEN, "windows").andExpect {
            status { isBadRequest() }
            jsonPath("$.error.code") { value("INVALID_REQUEST") }
        }
        register(USER, " ", "ios").andExpect { status { isBadRequest() } }
    }

    @Test
    fun `토큰 없이 부르면 401을 돌려준다`() {
        mockMvc
            .post("/devices") {
                contentType = MediaType.APPLICATION_JSON
                content = """{"token": "$TOKEN", "platform": "ios"}"""
            }.andExpect { status { isUnauthorized() } }
    }

    @Test
    fun `해제하면 내 토큰을 지우고, 다시 해제해도 204를 돌려준다`() {
        register(USER, TOKEN, "android")

        unregister(USER, TOKEN).andExpect { status { isNoContent() } }
        assertThat(rows()).isEmpty()

        unregister(USER, TOKEN).andExpect { status { isNoContent() } }
    }

    @Test
    fun `남의 토큰은 해제해도 지워지지 않는다`() {
        register(OTHER_USER, TOKEN, "android")

        unregister(USER, TOKEN).andExpect { status { isNoContent() } }

        assertThat(rows()).containsExactly(Row(OTHER_USER, TOKEN, "android"))
    }

    private fun register(
        userId: Long,
        token: String,
        platform: String,
    ): ResultActionsDsl =
        mockMvc.post("/devices") {
            contentType = MediaType.APPLICATION_JSON
            content = """{"token": "$token", "platform": "$platform"}"""
            header("Authorization", TestTokens.bearer(userId))
        }

    private fun unregister(
        userId: Long,
        token: String,
    ): ResultActionsDsl =
        mockMvc.delete("/devices") {
            contentType = MediaType.APPLICATION_JSON
            content = """{"token": "$token"}"""
            header("Authorization", TestTokens.bearer(userId))
        }

    private fun rows(): List<Row> =
        jdbcTemplate.query("SELECT user_id, token, platform FROM device_tokens ORDER BY id") { rs, _ ->
            Row(rs.getLong("user_id"), rs.getString("token"), rs.getString("platform"))
        }

    private data class Row(
        val userId: Long,
        val token: String,
        val platform: String,
    )

    companion object {
        private const val USER = 1L
        private const val OTHER_USER = 2L

        /** 실제 FCM 토큰처럼 `:`가 들어 있어요 */
        private const val TOKEN = "dQw4w9WgXcQ:APA91bHun4MxP5egoKMwt2KZFBaFUH-1RYqx"
    }
}
