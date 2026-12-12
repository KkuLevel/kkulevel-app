package com.kkulevel.migration

import com.kkulevel.support.IntegrationTest
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.jdbc.core.JdbcTemplate

/**
 * V18: 친구 요청 알림은 약속 id 없이 보낸 사람과 함께 남고, 약속 알림은 계속 약속 id가 있어야 해요. 수신 설정에 친구 요청 컬럼이 생겨요.
 * 빈 DB에 한 번 적용되므로 V18 전에 있던 줄은 만들 수 없어서, 그 줄이 켠 값으로 채워지는 것은 컬럼 정의(NOT NULL DEFAULT true)로 확인해요.
 */
@IntegrationTest
class FriendRequestNotificationMigrationTest(
    @Autowired private val jdbcTemplate: JdbcTemplate,
) {
    @AfterEach
    fun cleanUp() {
        jdbcTemplate.update("DELETE FROM notifications WHERE user_id = ?", USER)
        jdbcTemplate.update("DELETE FROM notification_settings WHERE user_id = ?", USER)
    }

    @Test
    fun `V18 뒤에는 friend_request만 약속 id 없이 보낸 사람과 함께 저장되고 invite는 받지 않는다`() {
        assertThat(
            jdbcTemplate.queryForList("SELECT version FROM flyway_schema_history WHERE success", String::class.java),
        ).contains("18")

        insertNotification("friend_request", null, actor = ACTOR)
        assertThat(
            jdbcTemplate.queryForObject(
                "SELECT count(*) FROM notifications WHERE user_id = ? AND appointment_id IS NULL",
                Long::class.java,
                USER,
            ),
        ).isEqualTo(1)

        // 약속 id와 종류가 어긋나거나, 친구 요청에 보낸 사람이 없거나, 없는 사용자를 보낸 사람으로 넣으면 막아요
        for (
        (type, appointmentId, actor) in
        listOf(
            Triple("friend_request", 7L, ACTOR),
            Triple("result", null, null),
            Triple("friend_request", null, null),
            Triple("friend_request", null, NOT_EXISTING_USER),
            Triple("invite", 7L, null),
        )
        ) {
            assertThatThrownBy { insertNotification(type, appointmentId, actor) }
                .isInstanceOf(DataIntegrityViolationException::class.java)
        }
        // 약속 알림은 지금처럼 보낸 사람 없이 저장돼요
        insertNotification("result", 7L, actor = null)
    }

    @Test
    fun `수신 설정의 friend_request는 NOT NULL DEFAULT true라 값을 빼고 넣으면 켜져 있다`() {
        jdbcTemplate.update("INSERT INTO notification_settings (user_id, result, updated_at) VALUES (?, false, now())", USER)

        assertThat(
            jdbcTemplate.queryForObject(
                "SELECT friend_request FROM notification_settings WHERE user_id = ?",
                Boolean::class.java,
                USER,
            ),
        ).isTrue()
        // ADD COLUMN ... NOT NULL DEFAULT true라서 V18 전에 있던 줄도 true로 채워져요
        assertThat(
            jdbcTemplate.queryForMap(
                """
                SELECT is_nullable, column_default FROM information_schema.columns
                WHERE table_name = 'notification_settings' AND column_name = 'friend_request'
                """.trimIndent(),
            ),
        ).containsEntry("is_nullable", "NO")
            .containsEntry("column_default", "true")
    }

    private fun insertNotification(
        type: String,
        appointmentId: Long?,
        actor: Long?,
    ) {
        jdbcTemplate.update(
            """
            INSERT INTO notifications (user_id, type, appointment_id, actor_user_id, title, body, created_at)
            VALUES (?, ?, ?, ?, 't', 'b', now())
            """.trimIndent(),
            USER,
            type,
            appointmentId,
            actor,
        )
    }

    private companion object {
        const val USER = 98L
        const val ACTOR = 99L
        const val NOT_EXISTING_USER = 999_999L
    }
}
