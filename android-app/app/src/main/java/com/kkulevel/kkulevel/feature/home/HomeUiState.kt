package com.kkulevel.kkulevel.feature.home

import com.kkulevel.kkulevel.core.designsystem.KkuAppointmentStatus
import com.kkulevel.kkulevel.data.model.AppointmentStatus
import com.kkulevel.kkulevel.data.model.AppointmentSummary
import com.kkulevel.kkulevel.data.model.PendingFeedback
import com.kkulevel.kkulevel.feature.appointment.appointmentDate
import com.kkulevel.kkulevel.feature.appointment.appointmentSchedule
import com.kkulevel.kkulevel.navigation.KkuRoute
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/** 03 홈이 그릴 값이에요. */
data class HomeUiState(
    val appointments: HomeAppointments = HomeAppointments.Loading,
    /** 피드백을 안 남긴 지난 약속 중 가장 최근 것. 없거나 못 불러왔으면 null */
    val banner: HomeBanner? = null,
    /** 당겨서 새로고침하는 중 */
    val refreshing: Boolean = false,
)

sealed interface HomeAppointments {
    data object Loading : HomeAppointments

    data class Error(val message: String) : HomeAppointments

    /** [upcoming]은 시작 시각 순, [past]는 최근 것부터예요. */
    data class Loaded(val upcoming: List<HomeCard>, val past: List<HomeCard>) : HomeAppointments {
        val isEmpty: Boolean get() = upcoming.isEmpty() && past.isEmpty()
    }
}

/** 약속 카드 한 장. 누르면 [destination]으로 가요. */
data class HomeCard(
    val id: Long,
    val title: String,
    val schedule: String,
    val participantCount: Int,
    val status: KkuAppointmentStatus,
    val footer: String,
    val destination: KkuRoute,
)

data class HomeBanner(val appointmentId: Long, val text: String)

/** 카드 상태 3가지(Figma 03 메모): 결과가 나왔으면 06, 내가 아직 안 냈으면 05, 냈으면 05-B로 가요. */
internal fun homeCard(item: AppointmentSummary, zone: ZoneId): HomeCard {
    val progress = "${item.submittedCount}/${item.participantCount} 완료"
    val resulted = item.status == AppointmentStatus.RESULTED || item.status == AppointmentStatus.DONE
    val status = when {
        resulted -> KkuAppointmentStatus.Resulted
        !item.mySubmitted -> KkuAppointmentStatus.MyInputNeeded
        else -> KkuAppointmentStatus.WaitingForOthers
    }
    val (footer, destination) = when (status) {
        KkuAppointmentStatus.Resulted -> "결과가 나왔어요" to KkuRoute.Result(item.id)
        KkuAppointmentStatus.MyInputNeeded -> "내 입력이 필요해요 · $progress" to KkuRoute.LevelInput(item.id)
        KkuAppointmentStatus.WaitingForOthers -> "다른 사람 입력 기다리는 중 · $progress" to KkuRoute.LevelWaiting(item.id)
    }
    return HomeCard(
        id = item.id,
        title = item.title,
        schedule = appointmentSchedule(item.startsAt, item.place, zone),
        participantCount = item.participantCount,
        status = status,
        footer = footer,
        destination = destination,
    )
}

/** 시작 시각이 [now] 전이면 지난 약속이에요. 다가오는 약속은 서버 순서(시작 시각 순) 그대로 둬요. */
internal fun homeSections(items: List<AppointmentSummary>, now: ZonedDateTime): HomeAppointments.Loaded {
    val (past, upcoming) = items.partition { it.startsAt.toInstant().isBefore(now.toInstant()) }
    return HomeAppointments.Loaded(
        upcoming = upcoming.map { homeCard(it, now.zone) },
        past = past.sortedByDescending { it.startsAt.toInstant() }.map { homeCard(it, now.zone) },
    )
}

/** "어제 '을지로 저녁' 어땠어요? 피드백 남기기". 대기 목록에서 가장 최근 약속 하나만 써요. */
internal fun feedbackBanner(pending: List<PendingFeedback>, now: ZonedDateTime): HomeBanner? {
    val item = pending.maxByOrNull { it.startsAt.toInstant() } ?: return null
    return HomeBanner(item.appointmentId, "${dayLabel(item.startsAt, now)} '${item.title}' 어땠어요? 피드백 남기기")
}

/** 오늘·어제면 그 말로, 그 전이면 "11.21 (토)"로 써요. 날짜만 비교해요. */
private fun dayLabel(startsAt: OffsetDateTime, now: ZonedDateTime): String {
    val day = startsAt.atZoneSameInstant(now.zone).toLocalDate()
    return when (ChronoUnit.DAYS.between(day, now.toLocalDate())) {
        0L -> "오늘"
        1L -> "어제"
        else -> appointmentDate(startsAt, now.zone)
    }
}
