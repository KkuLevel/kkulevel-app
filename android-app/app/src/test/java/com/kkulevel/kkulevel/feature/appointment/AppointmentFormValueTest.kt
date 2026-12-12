package com.kkulevel.kkulevel.feature.appointment

import java.time.LocalDate
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private val Seoul = ZoneId.of("Asia/Seoul")

class AppointmentFormValueTest {
    private val filled = AppointmentFormValue("토요일 성수 브런치", LocalDate.of(2026, 12, 13), LocalTime.of(13, 0))

    @Test
    fun `이름과 날짜와 시간을 다 채워야 만들 수 있고 장소는 없어도 된다`() {
        assertTrue(filled.ready)
        assertFalse(filled.copy(title = "   ").ready)
        assertFalse(filled.copy(date = null).ready)
        assertFalse(filled.copy(time = null).ready)
    }

    @Test
    fun `시작 시각에 기기 시간대의 오프셋을 붙인다`() {
        assertEquals(OffsetDateTime.parse("2026-12-13T13:00+09:00"), filled.startsAt(Seoul))
        assertEquals(OffsetDateTime.parse("2026-12-13T13:00-05:00"), filled.startsAt(ZoneId.of("America/New_York")))
        assertNull(filled.copy(time = null).startsAt(Seoul))
    }

    @Test
    fun `이름과 장소는 앞뒤 공백을 지우고 빈 장소는 보내지 않는다`() {
        val value = filled.copy(title = "  동아리 회식 ", place = "  흑석역  ")

        assertEquals("동아리 회식", value.trimmedTitle)
        assertEquals("흑석역", value.placeOrNull)
        assertNull(value.copy(place = "   ").placeOrNull)
    }

    @Test
    fun `이름은 50자, 장소는 100자까지만 받는다`() {
        assertEquals(50, filled.withTitle("가".repeat(60)).title.length)
        assertEquals(100, filled.withPlace("나".repeat(120)).place.length)
        assertEquals("성수", filled.withPlace("성수").place)
    }

    @Test
    fun `경계에 걸린 이모지는 반쪽만 남기지 않고 통째로 뺀다`() {
        // "😀"는 UTF-16 두 단위라 49자 뒤에 오면 50번째 칸에 앞 절반만 걸려요
        val title = filled.withTitle("가".repeat(49) + "😀").title
        assertEquals("가".repeat(49), title)
        assertFalse(title.last().isHighSurrogate())
        // 끝까지 들어가면 그대로 둬요
        assertEquals("가".repeat(48) + "😀", filled.withTitle("가".repeat(48) + "😀" + "나").title)
        assertEquals("나".repeat(99), filled.withPlace("나".repeat(99) + "😀").place)
    }

    @Test
    fun `10에서 고칠 때는 원래 시각을 기기 시간대로 바꿔 채운다`() {
        val value = AppointmentFormValue.of("을지로 저녁", OffsetDateTime.parse("2026-12-10T10:00:30Z"), null, Seoul)

        assertEquals(AppointmentFormValue("을지로 저녁", LocalDate.of(2026, 12, 10), LocalTime.of(19, 0), ""), value)
        assertEquals(OffsetDateTime.parse("2026-12-10T19:00+09:00"), value.startsAt(Seoul))
    }

    @Test
    fun `선택 칸에는 날짜와 시간을 카드와 같은 모양으로 보여 준다`() {
        assertEquals("12.13 (일)", appointmentDate(LocalDate.of(2026, 12, 13)))
        assertEquals("오후 1:00", appointmentTime(LocalTime.of(13, 0)))
        assertEquals("오전 12:05", appointmentTime(LocalTime.of(0, 5)))
    }
}
