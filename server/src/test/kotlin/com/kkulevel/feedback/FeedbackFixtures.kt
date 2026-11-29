package com.kkulevel.feedback

import org.springframework.jdbc.core.JdbcTemplate
import java.time.OffsetDateTime
import java.time.ZoneOffset

/**
 * feedback 테스트용 약속을 DB에 바로 넣어요. appointment의 엔티티를 쓰지 않으려고 SQL로 넣어요.
 * [joined]는 참여자 id → 결과 레벨(레벨을 안 냈으면 null)이에요.
 */
class FeedbackFixtures(
    private val jdbcTemplate: JdbcTemplate,
) {
    fun appointment(
        title: String,
        startsAt: OffsetDateTime,
        status: String = "resulted",
        joined: Map<Long, Int?>,
        declined: List<Long> = emptyList(),
    ): Long {
        val id =
            jdbcTemplate.queryForObject(
                """
                INSERT INTO appointments (creator_id, title, starts_at, invite_code, status, created_at)
                VALUES (?, ?, ?, ?, ?, ?) RETURNING id
                """.trimIndent(),
                Long::class.java,
                joined.keys.first(),
                title,
                startsAt,
                "C${nextCode++}",
                status,
                startsAt.minusDays(7),
            ) ?: error("appointment insert returned no id")
        joined.forEach { (userId, level) -> participant(id, userId, "joined", level, startsAt.minusDays(6)) }
        declined.forEach { participant(id, it, "declined", null, startsAt.minusDays(6)) }
        return id
    }

    /** 기준 착장 평가를 마친 사용자처럼 스케일을 넣어요. scale의 엔티티 대신 SQL로 넣어요 */
    fun scale(
        userId: Long,
        feedbackOffset: Double = 0.0,
    ) {
        jdbcTemplate.update(
            "INSERT INTO user_scales (user_id, a, b, feedback_offset, updated_at) VALUES (?, 1.0, 0.0, ?, now())",
            userId,
            feedbackOffset,
        )
    }

    fun feedbackOffset(userId: Long): Double? =
        jdbcTemplate
            .query("SELECT feedback_offset FROM user_scales WHERE user_id = ?", { rs, _ -> rs.getDouble(1) }, userId)
            .singleOrNull()

    fun feedbackRows(): List<Triple<Long, Long, String>> =
        jdbcTemplate.query("SELECT appointment_id, user_id, answer FROM appointment_feedbacks") { rs, _ ->
            Triple(rs.getLong("appointment_id"), rs.getLong("user_id"), rs.getString("answer"))
        }

    fun cleanUp() {
        jdbcTemplate.update("DELETE FROM appointment_feedbacks")
        jdbcTemplate.update("DELETE FROM appointment_participants")
        jdbcTemplate.update("DELETE FROM appointments")
        jdbcTemplate.update("DELETE FROM user_scales")
    }

    private fun participant(
        appointmentId: Long,
        userId: Long,
        status: String,
        level: Int?,
        joinedAt: OffsetDateTime,
    ) {
        jdbcTemplate.update(
            """
            INSERT INTO appointment_participants
                (appointment_id, user_id, status, selected_level, submitted_at, result_level, joined_at)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            """.trimIndent(),
            appointmentId,
            userId,
            status,
            level,
            level?.let { joinedAt },
            level,
            joinedAt,
        )
    }

    companion object {
        val SEOUL: ZoneOffset = ZoneOffset.ofHours(9)
        private var nextCode = 100000
    }
}
