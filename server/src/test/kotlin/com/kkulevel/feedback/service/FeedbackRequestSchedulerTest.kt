package com.kkulevel.feedback.service

import com.kkulevel.appointment.dto.FeedbackTarget
import com.kkulevel.appointment.service.AppointmentService
import com.kkulevel.notify.domain.NotificationType
import com.kkulevel.notify.dto.NotificationContent
import com.kkulevel.notify.service.NotifyService
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.mockito.Mockito.doThrow
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.`when`
import java.time.Clock
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset

class FeedbackRequestSchedulerTest {
    private val appointmentService = mock(AppointmentService::class.java)
    private val notifyService = mock(NotifyService::class.java)
    private val before = OffsetDateTime.parse("2026-11-28T00:00:00+09:00")
    private val after = before.minusDays(3)
    private val first = FeedbackTarget(7, "성수 브런치", listOf(1, 2))
    private val second = FeedbackTarget(8, "저녁 약속", listOf(3, 4))

    @ParameterizedTest
    @CsvSource(
        "2026-11-28T00:59:59Z, 2026-11-27T00:00:00+09:00",
        "2026-11-28T01:00:00Z, 2026-11-28T00:00:00+09:00",
        "2026-11-28T14:59:59Z, 2026-11-28T00:00:00+09:00",
        "2026-11-28T15:00:00Z, 2026-11-28T00:00:00+09:00",
        "2026-12-31T15:00:00Z, 2026-12-31T00:00:00+09:00",
    )
    fun `UTC Clock이어도 서울 시각 10시와 날짜 경계에 맞는 3일 범위를 조회한다`(
        instant: String,
        expectedBefore: String,
    ) {
        val expected = OffsetDateTime.parse(expectedBefore)
        val clock = Clock.fixed(Instant.parse(instant), ZoneOffset.UTC)

        FeedbackRequestScheduler(appointmentService, notifyService, clock).sendRequests()

        verify(appointmentService).findFeedbackTargets(expected.minusDays(3), expected)
        verifyNoInteractions(notifyService)
    }

    @Test
    fun `이미 한 명에게라도 기록된 약속은 빼고 남은 약속의 참여자 전원에게 보낸다`() {
        `when`(appointmentService.findFeedbackTargets(after, before)).thenReturn(listOf(first, second))
        `when`(notifyService.findSentAppointmentIds(listOf(7L, 8L), NotificationType.FEEDBACK_REQUEST)).thenReturn(setOf(7L))

        scheduler().sendRequests()

        verify(notifyService, never()).send(first.userIds, first.appointmentId, NotificationContent.FeedbackRequest(first.title))
        verify(notifyService).send(second.userIds, second.appointmentId, NotificationContent.FeedbackRequest(second.title))
    }

    @Test
    fun `약속 하나의 저장이 실패해도 다음 약속은 보낸다`() {
        `when`(appointmentService.findFeedbackTargets(after, before)).thenReturn(listOf(first, second))
        doThrow(IllegalStateException("DB write failed"))
            .`when`(notifyService)
            .send(first.userIds, first.appointmentId, NotificationContent.FeedbackRequest(first.title))

        scheduler().sendRequests()

        verify(notifyService).send(second.userIds, second.appointmentId, NotificationContent.FeedbackRequest(second.title))
    }

    @Test
    fun `대상 약속이 없으면 발송 기록 조회와 발송을 하지 않는다`() {
        scheduler().sendRequests()

        verifyNoInteractions(notifyService)
    }

    private fun scheduler() =
        FeedbackRequestScheduler(
            appointmentService,
            notifyService,
            Clock.fixed(Instant.parse("2026-11-28T01:00:00Z"), ZoneOffset.UTC),
        )
}
