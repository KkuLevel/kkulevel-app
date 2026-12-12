package com.kkulevel.kkulevel.feature.appointment

import com.kkulevel.kkulevel.core.designsystem.KKU_NETWORK_ERROR
import com.kkulevel.kkulevel.data.model.AppointmentStatus
import com.kkulevel.kkulevel.feature.errorCode
import java.time.LocalDate
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId

// 03, 04, 04-B, 05, 05-B, 06, 10이 같이 쓰는 약속 문구예요. Flutter app/lib/features/appointment/widgets/appointment_texts.dart를 옮겼어요.

/** 약속 API 오류를 보여 줄 문구로 바꿔요. 서버의 message는 보여 주지 않아요. */
internal fun appointmentErrorText(failure: Exception): String = appointmentErrorText(errorCode(failure))

internal fun appointmentErrorText(code: String?): String = when (code) {
    "APPOINTMENT_NOT_FOUND" -> "없는 약속이에요"
    "SCALE_REQUIRED" -> "기준 착장 평가가 필요해요"
    "APPOINTMENT_FORBIDDEN" -> "참여 중인 약속이 아니에요"
    "APPOINTMENT_NOT_COLLECTING" -> "레벨을 받는 중인 약속이 아니에요"
    "APPOINTMENT_ALREADY_CANCELLED" -> "이미 취소된 약속이에요"
    "APPOINTMENT_ALREADY_JOINED" -> "이미 참여 중인 약속이에요"
    "INVITE_CODE_NOT_FOUND" -> "없는 초대 코드예요"
    "APPOINTMENT_NOT_RESULTED" -> "아직 결과가 나오지 않았어요"
    "APPOINTMENT_TOO_FEW_SUBMISSIONS" -> "2명 이상 레벨을 입력해야 결과를 낼 수 있어요"
    "SCALE_NOT_FOUND" -> "기준 착장 평가를 마치지 않은 참여자가 있어요"
    "NETWORK_ERROR", "TIMEOUT" -> KKU_NETWORK_ERROR
    else -> "잠시 후 다시 시도해 주세요"
}

private val Weekdays = listOf("월", "화", "수", "목", "금", "토", "일")

/** "11.7 (토)". 기기 시간대로 바꿔서 써요. */
internal fun appointmentDate(startsAt: OffsetDateTime, zone: ZoneId = ZoneId.systemDefault()): String =
    appointmentDate(startsAt.atZoneSameInstant(zone).toLocalDate())

/** "11.7 (토)" */
internal fun appointmentDate(date: LocalDate): String =
    "${date.monthValue}.${date.dayOfMonth} (${Weekdays[date.dayOfWeek.value - 1]})"

/** "오후 1:00", "오전 12:30" */
internal fun appointmentTime(startsAt: OffsetDateTime, zone: ZoneId = ZoneId.systemDefault()): String =
    appointmentTime(startsAt.atZoneSameInstant(zone).toLocalTime())

/** "오후 1:00", "오전 12:30" */
internal fun appointmentTime(time: LocalTime): String {
    val period = if (time.hour < 12) "오전" else "오후"
    val hour = if (time.hour % 12 == 0) 12 else time.hour % 12
    return "$period $hour:${time.minute.toString().padStart(2, '0')}"
}

/** 카드와 요약 줄의 "11.7 (토) 오후 1:00 · 성수". 장소가 없으면 일시만 써요. */
internal fun appointmentSchedule(
    startsAt: OffsetDateTime,
    place: String?,
    zone: ZoneId = ZoneId.systemDefault(),
): String {
    val time = "${appointmentDate(startsAt, zone)} ${appointmentTime(startsAt, zone)}"
    return if (place.isNullOrBlank()) time else "$time · $place"
}

/** 참여할 수 없는 약속의 안내. 입력을 받는 중이면 null이에요. */
internal fun closedNotice(status: AppointmentStatus): String? = when (status) {
    AppointmentStatus.COLLECTING -> null
    AppointmentStatus.RESULTED -> "결과가 나온 약속이에요"
    AppointmentStatus.CANCELLED -> "취소된 약속이에요"
    AppointmentStatus.DONE -> "끝난 약속이에요"
}
