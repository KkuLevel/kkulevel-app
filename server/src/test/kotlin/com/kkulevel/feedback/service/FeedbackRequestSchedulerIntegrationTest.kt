package com.kkulevel.feedback.service

import com.kkulevel.appointment.service.AppointmentService
import com.kkulevel.notify.dto.NotificationContent
import com.kkulevel.notify.service.NotifyService
import com.kkulevel.support.IntegrationTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.context.ApplicationContext
import org.springframework.jdbc.core.JdbcTemplate
import java.time.Clock
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset

@IntegrationTest
class FeedbackRequestSchedulerIntegrationTest(
    @Autowired private val appointmentService: AppointmentService,
    @Autowired private val notifyService: NotifyService,
    @Autowired private val jdbcTemplate: JdbcTemplate,
    @Autowired private val context: ApplicationContext,
) {
    @AfterEach
    fun cleanUp() {
        jdbcTemplate.update("DELETE FROM notifications")
        jdbcTemplate.update("DELETE FROM appointment_participants")
        jdbcTemplate.update("DELETE FROM appointments")
    }

    @Test
    fun `3일 범위만 보내고 일부 참여자에게 기록된 약속과 두 번째 실행은 건너뛴다`() {
        val before = OffsetDateTime.parse("2026-11-28T00:00:00+09:00")
        val after = before.minusDays(3)
        val earliest = appointment("경계 포함", after)
        val yesterday = appointment("어제", before.minusHours(1))
        val alreadySent = appointment("일부 발송", before.minusDays(2))
        appointment("범위 이전", after.minusSeconds(1))
        appointment("오늘 제외", before)
        appointment("결과 전 제외", before.minusDays(1), "collecting")
        appointment("취소 제외", before.minusDays(1), "cancelled")
        notifyService.send(listOf(1L), alreadySent, NotificationContent.FeedbackRequest("일부 발송"))
        val scheduler =
            FeedbackRequestScheduler(
                appointmentService,
                notifyService,
                Clock.fixed(Instant.parse("2026-11-28T01:00:00Z"), ZoneOffset.UTC),
            )

        scheduler.sendRequests()
        scheduler.sendRequests()

        val rows =
            jdbcTemplate.query("SELECT appointment_id, user_id FROM notifications WHERE type = 'feedback_request'") { rs, _ ->
                rs.getLong("appointment_id") to rs.getLong("user_id")
            }
        assertThat(rows).containsExactlyInAnyOrder(earliest to 1L, earliest to 2L, yesterday to 1L, yesterday to 2L, alreadySent to 1L)
    }

    @Test
    fun `통합 테스트에서는 스케줄러가 자동 실행되지 않도록 빈을 끈다`() {
        assertThat(context.getBeansOfType(FeedbackRequestScheduler::class.java)).isEmpty()
    }

    private fun appointment(
        title: String,
        startsAt: OffsetDateTime,
        status: String = "resulted",
    ): Long {
        val id =
            jdbcTemplate.queryForObject(
                """
                INSERT INTO appointments (creator_id, title, starts_at, invite_code, status, created_at)
                VALUES (1, ?, ?, ?, ?, now()) RETURNING id
                """.trimIndent(),
                Long::class.java,
                title,
                startsAt,
                "S${nextCode++}",
                status,
            )!!
        for (user in listOf(1L, 2L)) {
            jdbcTemplate.update(
                """
                INSERT INTO appointment_participants (appointment_id, user_id, status, joined_at)
                VALUES (?, ?, 'joined', now())
                """.trimIndent(),
                id,
                user,
            )
        }
        return id
    }

    companion object {
        private var nextCode = 650000
    }
}
