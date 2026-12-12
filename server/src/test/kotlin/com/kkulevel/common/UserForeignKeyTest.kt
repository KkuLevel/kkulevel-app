package com.kkulevel.common

import com.kkulevel.support.IntegrationTest
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.jdbc.core.JdbcTemplate
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** 사용자 id 컬럼이 모두 users를 가리키는지 확인해요 (#124, docs/erd.md의 FK). */
@IntegrationTest
class UserForeignKeyTest(
    @Autowired private val jdbcTemplate: JdbcTemplate,
) {
    @Test
    fun `사용자 id 컬럼마다 users 외래키가 있다`() {
        val columns =
            jdbcTemplate
                .queryForList(
                    """
                    SELECT kcu.table_name || '.' || kcu.column_name AS col
                    FROM information_schema.table_constraints tc
                    JOIN information_schema.key_column_usage kcu
                      ON tc.constraint_name = kcu.constraint_name AND tc.table_schema = kcu.table_schema
                    JOIN information_schema.constraint_column_usage ccu
                      ON tc.constraint_name = ccu.constraint_name AND tc.table_schema = ccu.table_schema
                    WHERE tc.constraint_type = 'FOREIGN KEY' AND ccu.table_name = 'users' AND ccu.column_name = 'id'
                    """.trimIndent(),
                    String::class.java,
                ).toSet()

        assertEquals(USER_COLUMNS, columns)
    }

    @Test
    fun `users에 없는 사용자 id로는 행을 넣을 수 없다`() {
        assertFailsWith<DataIntegrityViolationException> {
            jdbcTemplate.update(
                "INSERT INTO user_scales (user_id, a, b, feedback_offset, updated_at) VALUES (?, 1, 0, 0, now())",
                NOT_EXISTING_USER,
            )
        }
    }

    @Test
    fun `테스트 DB에는 사용자 1~100이 미리 있고 새 사용자는 101번부터 받는다`() {
        val fixtureCount = jdbcTemplate.queryForObject("SELECT count(*) FROM users WHERE id BETWEEN 1 AND 100", Long::class.java)
        val nextId = jdbcTemplate.queryForObject("SELECT nextval(pg_get_serial_sequence('users', 'id'))", Long::class.java)

        assertEquals(100L, fixtureCount)
        assertTrue(checkNotNull(nextId) > 100, "next user id is $nextId")
    }

    companion object {
        private const val NOT_EXISTING_USER = 999_999L

        private val USER_COLUMNS =
            setOf(
                "level_photos.user_id",
                "device_tokens.user_id",
                "user_scales.user_id",
                "notifications.user_id",
                "notifications.actor_user_id",
                "appointments.creator_id",
                "appointment_participants.user_id",
                "appointment_feedbacks.user_id",
                "onboarding_ratings.user_id",
                "friendships.user_id",
                "friendships.friend_id",
                "notification_settings.user_id",
            )
    }
}
