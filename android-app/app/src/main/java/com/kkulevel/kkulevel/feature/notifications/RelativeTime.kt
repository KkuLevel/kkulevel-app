package com.kkulevel.kkulevel.feature.notifications

import java.time.Duration
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/** 알림 아래에 보이는 상대 시간이에요. 문구는 화면이 문자열 리소스로 바꿔요 */
sealed interface RelativeTime {
    data object JustNow : RelativeTime

    data class MinutesAgo(val minutes: Long) : RelativeTime

    data class HoursAgo(val hours: Long) : RelativeTime

    data object Yesterday : RelativeTime

    data class DaysAgo(val days: Long) : RelativeTime

    /** 일주일이 넘으면 날짜로 보여줘요 */
    data class OnDate(val date: LocalDate) : RelativeTime
}

/**
 * [createdAt]이 [now]보다 얼마나 전인지 계산해요. 날짜는 [now]의 시간대(기기 시간대)의 달력으로 세요.
 * - 같은 날: "방금 전", "N분 전", "N시간 전"
 * - 전날: "어제" (23시 알림은 다음 날 0시 30분에도 "어제")
 * - 2~6일 전: "N일 전", 그 이전: 날짜
 */
fun relativeTime(
    createdAt: OffsetDateTime,
    now: ZonedDateTime,
): RelativeTime {
    val created = createdAt.atZoneSameInstant(now.zone)
    // 달력 날짜로 세어서 서머타임으로 하루가 23·25시간인 날에도 맞아요
    val days = ChronoUnit.DAYS.between(created.toLocalDate(), now.toLocalDate())
    return when {
        days <= 0 -> {
            val minutes = Duration.between(created.toInstant(), now.toInstant()).toMinutes()
            when {
                minutes < 1 -> RelativeTime.JustNow // 시계 오차로 미래여도 여기예요
                minutes < 60 -> RelativeTime.MinutesAgo(minutes)
                else -> RelativeTime.HoursAgo(minutes / 60)
            }
        }
        days == 1L -> RelativeTime.Yesterday
        days < 7 -> RelativeTime.DaysAgo(days)
        else -> RelativeTime.OnDate(created.toLocalDate())
    }
}
