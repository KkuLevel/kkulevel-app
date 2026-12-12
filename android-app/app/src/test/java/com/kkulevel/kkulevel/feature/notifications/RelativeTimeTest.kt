package com.kkulevel.kkulevel.feature.notifications

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

class RelativeTimeTest {
    // 서울 2026-12-10 12:00
    private val clock = Clock.fixed(Instant.parse("2026-12-10T03:00:00Z"), ZoneId.of("Asia/Seoul"))
    private val zoned = ZonedDateTime.now(clock)
    private val now = zoned.toOffsetDateTime()

    private fun at(created: OffsetDateTime, base: ZonedDateTime = zoned) = relativeTime(created, base)

    @Test
    fun `1분 안은 방금 전`() {
        assertEquals(RelativeTime.JustNow, at(now.minusSeconds(30)))
        assertEquals(RelativeTime.JustNow, at(now.plusMinutes(2))) // 시계 오차로 미래여도
    }

    @Test
    fun `분과 시간 단위`() {
        assertEquals(RelativeTime.MinutesAgo(5), at(now.minusMinutes(5)))
        assertEquals(RelativeTime.MinutesAgo(59), at(now.minusMinutes(59)))
        assertEquals(RelativeTime.HoursAgo(1), at(now.minusMinutes(60)))
        assertEquals(RelativeTime.HoursAgo(3), at(now.minusHours(3)))
        assertEquals(RelativeTime.HoursAgo(12), at(now.minusHours(12)))
    }

    @Test
    fun `하루 이상은 기기 시간대의 달력 날짜로 센다`() {
        assertEquals(RelativeTime.Yesterday, at(now.minusHours(24)))
        // UTC로는 12-08 23:00이지만 서울로는 12-09 08:00 이라 어제
        assertEquals(RelativeTime.Yesterday, at(OffsetDateTime.parse("2026-12-08T23:00:00Z")))
        assertEquals(RelativeTime.DaysAgo(2), at(now.minusDays(2)))
        assertEquals(RelativeTime.DaysAgo(6), at(now.minusDays(6)))
    }

    @Test
    fun `일주일이 넘으면 날짜`() {
        assertEquals(RelativeTime.OnDate(LocalDate.of(2026, 12, 3)), at(now.minusDays(7)))
    }

    @Test
    fun `자정 경계는 시간차가 아니라 날짜로 가른다`() {
        val seoul = ZoneId.of("Asia/Seoul")
        val midnight = ZonedDateTime.of(2026, 12, 10, 0, 30, 0, 0, seoul)
        fun seoulAt(day: Int, hour: Int, minute: Int) = ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, seoul).toOffsetDateTime()

        // 23시간 50분 전이지만 전날이라 "어제"
        assertEquals(RelativeTime.Yesterday, at(seoulAt(9, 0, 40), midnight))
        assertEquals(RelativeTime.MinutesAgo(20), at(seoulAt(10, 0, 10), midnight))
        // 24시간이 안 됐어도 이틀 전 날짜면 "2일 전"
        assertEquals(RelativeTime.DaysAgo(2), at(seoulAt(8, 23, 50), midnight))
    }

    @Test
    fun `서머타임으로 하루가 23시간이어도 달력 날짜로 센다`() {
        val ny = ZoneId.of("America/New_York")
        // 2026-03-08 미국 서머타임 시작: 이 날은 23시간
        val now = ZonedDateTime.of(2026, 3, 9, 0, 30, 0, 0, ny)
        val created = ZonedDateTime.of(2026, 3, 8, 0, 10, 0, 0, ny).toOffsetDateTime()

        assertEquals(RelativeTime.Yesterday, at(created, now))
    }
}
