package com.kkulevel.migration

import com.kkulevel.support.IntegrationTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.core.io.ClassPathResource
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator
import java.util.UUID
import javax.sql.DataSource

/**
 * V17은 앱이 뜰 때 빈 DB에 한 번 적용돼서, 탈퇴한 사용자의 행을 만든 뒤 같은 SQL을 다시 돌려 확인해요.
 * 여러 번 돌려도 결과가 같은 DELETE라 다시 돌려도 돼요.
 */
@IntegrationTest
class CleanupWithdrawnUserDataMigrationTest(
    @Autowired private val jdbcTemplate: JdbcTemplate,
    @Autowired private val dataSource: DataSource,
) {
    @AfterEach
    fun cleanUp() {
        jdbcTemplate.update("DELETE FROM friendships WHERE user_id = ? OR friend_id = ?", ACTIVE, ACTIVE)
        jdbcTemplate.update("DELETE FROM device_tokens WHERE token LIKE 'v17-%'")
        jdbcTemplate.update("DELETE FROM notification_settings WHERE user_id = ?", ACTIVE)
        jdbcTemplate.update("DELETE FROM level_photos WHERE user_id = ?", ACTIVE)
    }

    @Test
    fun `V17이 적용됐고 탈퇴한 사용자의 친구 관계, 기기 토큰, 알림 설정, 사진 행만 지운다`() {
        assertThat(
            jdbcTemplate.queryForList("SELECT version FROM flyway_schema_history WHERE success", String::class.java),
        ).contains("17")
        val withdrawn = newUser(withdrawn = true)
        val friend = newUser(withdrawn = false)
        for (user in listOf(withdrawn, ACTIVE)) {
            jdbcTemplate.update(
                "INSERT INTO device_tokens (user_id, token, platform, updated_at) VALUES (?, ?, 'android', now())",
                user,
                "v17-$user",
            )
            jdbcTemplate.update("INSERT INTO notification_settings (user_id, updated_at) VALUES (?, now())", user)
            jdbcTemplate.update(
                """
                INSERT INTO level_photos (user_id, level, slot, image_path, thumb_path, created_at, updated_at)
                VALUES (?, 1, 1, 'a.jpg', 'a_thumb.jpg', now(), now())
                """.trimIndent(),
                user,
            )
        }
        friendship(withdrawn, ACTIVE, "accepted")
        friendship(friend, withdrawn, "blocked")
        friendship(ACTIVE, friend, "pending")

        ResourceDatabasePopulator(ClassPathResource("db/migration/V17__cleanup_withdrawn_user_data.sql")).execute(dataSource)

        for (table in listOf("device_tokens", "notification_settings", "level_photos")) {
            assertThat(count("SELECT count(*) FROM $table WHERE user_id = ?", withdrawn)).isZero()
            assertThat(count("SELECT count(*) FROM $table WHERE user_id = ?", ACTIVE)).isEqualTo(1)
        }
        assertThat(count("SELECT count(*) FROM friendships WHERE user_id = ? OR friend_id = ?", withdrawn, withdrawn)).isZero()
        assertThat(count("SELECT count(*) FROM friendships WHERE user_id = ? AND friend_id = ?", ACTIVE, friend)).isEqualTo(1)
        jdbcTemplate.update("DELETE FROM friendships WHERE user_id = ? OR friend_id = ?", friend, friend)
    }

    private fun newUser(withdrawn: Boolean): Long =
        checkNotNull(
            jdbcTemplate.queryForObject(
                """
                INSERT INTO users (login_type, provider_sub, nickname, created_at, deleted_at)
                VALUES ('kakao', ?, 'v17', now(), CASE WHEN ? THEN now() END)
                RETURNING id
                """.trimIndent(),
                Long::class.java,
                if (withdrawn) null else "v17-${UUID.randomUUID()}",
                withdrawn,
            ),
        )

    private fun friendship(
        userId: Long,
        friendId: Long,
        status: String,
    ) {
        jdbcTemplate.update(
            "INSERT INTO friendships (user_id, friend_id, status, created_at) VALUES (?, ?, ?, now())",
            userId,
            friendId,
            status,
        )
    }

    private fun count(
        sql: String,
        vararg args: Any,
    ): Long = checkNotNull(jdbcTemplate.queryForObject(sql, Long::class.java, *args))

    private companion object {
        const val ACTIVE = 97L
    }
}
