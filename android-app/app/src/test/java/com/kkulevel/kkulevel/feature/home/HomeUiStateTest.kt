package com.kkulevel.kkulevel.feature.home

import com.kkulevel.kkulevel.data.model.AppointmentStatus
import com.kkulevel.kkulevel.data.model.AppointmentSummary
import com.kkulevel.kkulevel.data.model.PendingFeedback
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeUiStateTest {
    /** 2026-12-11 (금) 00:30, 서울 */
    private val now = ZonedDateTime.of(2026, 12, 11, 0, 30, 0, 0, ZoneId.of("Asia/Seoul"))

    private fun pending(id: Long, startsAt: String) =
        PendingFeedback(id, "약속 $id", OffsetDateTime.parse(startsAt), AppointmentStatus.RESULTED, 3, emptyList())

    @Test
    fun `배너 날짜는 기기 시간대의 날짜로 오늘·어제를 고르고, 그 전이면 월·일 (요일)로 쓴다`() {
        // UTC로는 어제(12.10)지만 서울로는 오늘이에요
        assertEquals("오늘 '약속 1' 어땠어요? 피드백 남기기", feedbackBanner(listOf(pending(1, "2026-12-10T15:10:00Z")), now)?.text)
        // 서울 날짜로 어제 23:50, 40분 전이에요
        assertEquals("어제 '약속 2' 어땠어요? 피드백 남기기", feedbackBanner(listOf(pending(2, "2026-12-10T23:50+09:00")), now)?.text)
        assertEquals("12.9 (수) '약속 3' 어땠어요? 피드백 남기기", feedbackBanner(listOf(pending(3, "2026-12-09T19:00+09:00")), now)?.text)
    }

    @Test
    fun `배너는 서버 순서와 관계없이 가장 최근 약속 하나만 보여 주고, 남길 약속이 없으면 없다`() {
        val banner = feedbackBanner(
            listOf(pending(4, "2026-12-01T19:00+09:00"), pending(5, "2026-12-08T19:00+09:00")),
            now,
        )

        assertEquals(5L, banner?.appointmentId)
        assertNull(feedbackBanner(emptyList(), now))
    }

    @Test
    fun `지금 시작하는 약속은 다가오는 약속이고 1초라도 지났으면 지난 약속이다`() {
        fun summary(id: Long, startsAt: ZonedDateTime) = AppointmentSummary(
            id, "약속 $id", startsAt.toOffsetDateTime(), null, AppointmentStatus.COLLECTING,
            createdByMe = false, mySubmitted = true, submittedCount = 1, participantCount = 2,
        )

        val sections = homeSections(listOf(summary(1, now.minusSeconds(1)), summary(2, now)), now)

        assertEquals(listOf(2L), sections.upcoming.map { it.id })
        assertEquals(listOf(1L), sections.past.map { it.id })
    }
}
