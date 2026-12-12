package com.kkulevel.notify.controller

import com.kkulevel.support.IntegrationTest
import com.kkulevel.support.TestTokens
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import java.sql.Timestamp
import java.time.Instant

@IntegrationTest
class NotificationControllerTest(
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val jdbcTemplate: JdbcTemplate,
) {
    @BeforeEach
    @AfterEach
    fun cleanUp() {
        jdbcTemplate.update("DELETE FROM notifications")
    }

    @Test
    fun `내 알림만 최신순으로 돌려준다`() {
        val older = insert(USER, "submitted", createdAt = "2026-12-10T12:00:00Z")
        val newer = insert(USER, "result", createdAt = "2026-12-11T12:00:00Z")
        insert(OTHER_USER, "result", createdAt = "2026-12-12T12:00:00Z")

        list(USER).andExpect {
            status { isOk() }
            jsonPath("$.items.length()") { value(2) }
            jsonPath("$.items[0].id") { value(newer) }
            jsonPath("$.items[0].type") { value("result") }
            jsonPath("$.items[0].appointment_id") { value(APPOINTMENT) }
            jsonPath("$.items[0].title") { value("결과가 나왔어요") }
            jsonPath("$.items[0].body") { value("본문") }
            jsonPath("$.items[0].created_at") { value("2026-12-11T21:00:00+09:00") }
            jsonPath("$.items[0].read_at") { value(null) }
            jsonPath("$.items[1].id") { value(older) }
        }
    }

    @Test
    fun `최근 100개까지만 돌려주고 가장 오래된 알림은 빠진다`() {
        val oldest = insert(USER, "result", createdAt = "2026-12-01T12:00:00Z")
        repeat(99) { insert(USER, "result", createdAt = "2026-12-10T12:00:00Z") }
        val newest = insert(USER, "result", createdAt = "2026-12-11T12:00:00Z")

        list(USER).andExpect {
            jsonPath("$.items.length()") { value(100) }
            jsonPath("$.items[0].id") { value(newest) }
            jsonPath("$.items[?(@.id == $oldest)]") { isEmpty() }
        }
    }

    @Test
    fun `알림 하나를 읽으면 204를 돌려주고 다시 읽어도 처음 시각을 그대로 둔다`() {
        val id = insert(USER, "result")

        read(USER, id).andExpect { status { isNoContent() } }
        val firstReadAt = readAt(id)
        assertThat(firstReadAt).isNotNull()

        read(USER, id).andExpect { status { isNoContent() } }
        assertThat(readAt(id)).isEqualTo(firstReadAt)
        list(USER).andExpect { jsonPath("$.items[0].read_at") { isNotEmpty() } }
    }

    @Test
    fun `남의 알림이나 없는 알림을 읽으면 404를 돌려준다`() {
        val others = insert(OTHER_USER, "result")

        read(USER, others).andExpect {
            status { isNotFound() }
            jsonPath("$.error.code") { value("NOTIFICATION_NOT_FOUND") }
        }
        read(USER, 999_999).andExpect { status { isNotFound() } }
        assertThat(readAt(others)).isNull()
    }

    @Test
    fun `모두 읽으면 내 안 읽은 알림만 읽음이 된다`() {
        val first = insert(USER, "result")
        val second = insert(USER, "submitted")
        val others = insert(OTHER_USER, "result")

        mockMvc
            .post("/notifications/read-all") { header("Authorization", TestTokens.bearer(USER)) }
            .andExpect { status { isNoContent() } }

        assertThat(readAt(first)).isNotNull()
        assertThat(readAt(second)).isNotNull()
        assertThat(readAt(others)).isNull()
    }

    @Test
    fun `토큰 없이 부르면 401을 돌려준다`() {
        mockMvc.get("/notifications").andExpect { status { isUnauthorized() } }
        mockMvc.post("/notifications/read-all").andExpect { status { isUnauthorized() } }
    }

    private fun list(userId: Long): ResultActionsDsl = mockMvc.get("/notifications") { header("Authorization", TestTokens.bearer(userId)) }

    private fun read(
        userId: Long,
        id: Long,
    ): ResultActionsDsl = mockMvc.post("/notifications/$id/read") { header("Authorization", TestTokens.bearer(userId)) }

    private fun insert(
        userId: Long,
        type: String,
        createdAt: String = "2026-12-10T12:00:00Z",
    ): Long =
        jdbcTemplate.queryForObject(
            """
            INSERT INTO notifications (user_id, type, appointment_id, title, body, created_at)
            VALUES (?, ?, ?, ?, '본문', ?) RETURNING id
            """.trimIndent(),
            Long::class.java,
            userId,
            type,
            APPOINTMENT,
            if (type == "result") "결과가 나왔어요" else "레벨 입력 1/3",
            Timestamp.from(Instant.parse(createdAt)),
        ) ?: error("insert returned no id")

    private fun readAt(id: Long): Timestamp? =
        jdbcTemplate.queryForObject("SELECT read_at FROM notifications WHERE id = ?", Timestamp::class.java, id)

    companion object {
        private const val USER = 1L
        private const val OTHER_USER = 2L
        private const val APPOINTMENT = 7L
    }
}
