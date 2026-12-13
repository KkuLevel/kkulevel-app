package com.kkulevel.kkulevel.feature.appointment

import com.kkulevel.kkulevel.core.designsystem.levelLabel
import com.kkulevel.kkulevel.core.network.KkuApiException
import com.kkulevel.kkulevel.data.model.AppointmentParticipant
import com.kkulevel.kkulevel.data.model.AppointmentStatus
import java.time.OffsetDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppointmentTextsTest {
    private val seoul = ZoneId.of("Asia/Seoul")

    @Test
    fun `약속 오류 코드마다 Flutter와 같은 문구를 쓴다`() {
        val expected = mapOf(
            "APPOINTMENT_NOT_FOUND" to "없는 약속이에요",
            "SCALE_REQUIRED" to "기준 착장 평가가 필요해요",
            "APPOINTMENT_FORBIDDEN" to "참여 중인 약속이 아니에요",
            "APPOINTMENT_NOT_COLLECTING" to "레벨을 받는 중인 약속이 아니에요",
            "APPOINTMENT_ALREADY_CANCELLED" to "이미 취소된 약속이에요",
            "APPOINTMENT_ALREADY_JOINED" to "이미 참여 중인 약속이에요",
            "INVITE_CODE_NOT_FOUND" to "없는 초대 코드예요",
            "APPOINTMENT_NOT_RESULTED" to "아직 결과가 나오지 않았어요",
            "APPOINTMENT_TOO_FEW_SUBMISSIONS" to "2명 이상 레벨을 입력해야 결과를 낼 수 있어요",
            "SCALE_NOT_FOUND" to "기준 착장 평가를 마치지 않은 참여자가 있어요",
            "NETWORK_ERROR" to "인터넷 연결을 확인해 주세요",
            "TIMEOUT" to "인터넷 연결을 확인해 주세요",
            "INTERNAL_ERROR" to "잠시 후 다시 시도해 주세요",
        )
        expected.forEach { (code, text) -> assertEquals(code, text, appointmentErrorText(code)) }
        assertEquals("잠시 후 다시 시도해 주세요", appointmentErrorText(null as String?))
    }

    @Test
    fun `서버 오류와 가짜 저장소 오류 모두 코드로 문구를 고른다`() {
        assertEquals("없는 초대 코드예요", appointmentErrorText(KkuApiException("INVITE_CODE_NOT_FOUND", 404)))
        assertEquals("이미 취소된 약속이에요", appointmentErrorText(KkuApiException("APPOINTMENT_ALREADY_CANCELLED", 409)))
        assertEquals("잠시 후 다시 시도해 주세요", appointmentErrorText(IllegalStateException("message는 보여 주지 않아요")))
    }

    @Test
    fun `일시는 기기 시간대로 바꿔 월·일 (요일) 오전·오후 시각으로 쓴다`() {
        val startsAt = OffsetDateTime.parse("2026-11-07T04:00:00Z")

        assertEquals("11.7 (토)", appointmentDate(startsAt, seoul))
        assertEquals("오후 1:00", appointmentTime(startsAt, seoul))
        assertEquals("11.7 (토) 오후 1:00 · 성수", appointmentSchedule(startsAt, "성수", seoul))
    }

    @Test
    fun `자정은 오전 12시, 정오는 오후 12시로 쓰고 분은 두 자리로 쓴다`() {
        assertEquals("오전 12:05", appointmentTime(OffsetDateTime.parse("2026-12-01T00:05+09:00"), seoul))
        assertEquals("오후 12:30", appointmentTime(OffsetDateTime.parse("2026-12-01T12:30+09:00"), seoul))
        assertEquals("오전 9:00", appointmentTime(OffsetDateTime.parse("2026-12-01T09:00+09:00"), seoul))
    }

    @Test
    fun `장소가 없거나 비어 있으면 일시만 쓴다`() {
        val startsAt = OffsetDateTime.parse("2026-12-14T11:30+09:00")

        assertEquals("12.14 (월) 오전 11:30", appointmentSchedule(startsAt, null, seoul))
        assertEquals("12.14 (월) 오전 11:30", appointmentSchedule(startsAt, " ", seoul))
    }

    @Test
    fun `입력을 받는 중이 아닌 약속만 참여 불가 안내가 있다`() {
        assertNull(closedNotice(AppointmentStatus.COLLECTING))
        assertEquals("결과가 나온 약속이에요", closedNotice(AppointmentStatus.RESULTED))
        assertEquals("취소된 약속이에요", closedNotice(AppointmentStatus.CANCELLED))
        assertEquals("끝난 약속이에요", closedNotice(AppointmentStatus.DONE))
    }

    @Test
    fun `추천 안내는 같거나 최대 네 단계까지 양방향 차이를 설명한다`() {
        assertEquals("처음 선택한 레벨 그대로 입어 보세요", recommendationGuide(3, 3))
        assertEquals("처음 선택한 것보다 두 단계 더 꾸며 보세요", recommendationGuide(2, 4))
        assertEquals("처음 선택한 것보다 네 단계 더 편하게 입어 보세요", recommendationGuide(5, 1))
    }

    @Test
    fun `모든 화면의 레벨 설명은 꾸밈 정도를 나타낸다`() {
        assertEquals(
            listOf("최대한 편하게", "가볍게 꾸미기", "적당히 신경 쓰기", "확실히 차려입기", "오늘은 제대로"),
            (1..5).map(::levelLabel),
        )
    }

    @Test
    fun `참여자 이름은 나와 닉네임을 쓰고 닉네임이 없으면 순서로 부른다`() {
        val participants = listOf(
            AppointmentParticipant(isMe = false, isCreator = true, submitted = true, nickname = null),
            AppointmentParticipant(isMe = false, isCreator = false, submitted = true, nickname = "서연"),
            AppointmentParticipant(isMe = true, isCreator = false, submitted = false, nickname = "내닉네임"),
            AppointmentParticipant(isMe = false, isCreator = false, submitted = false, nickname = " "),
            AppointmentParticipant(isMe = false, isCreator = false, submitted = false, nickname = null),
        )

        assertEquals(listOf("만든 사람", "서연", "나", "참여자 2", "참여자 3"), participantNames(participants))
    }
}
