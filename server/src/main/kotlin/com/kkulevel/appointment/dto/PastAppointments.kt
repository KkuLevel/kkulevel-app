package com.kkulevel.appointment.dto

import com.kkulevel.appointment.domain.AppointmentStatus
import java.time.OffsetDateTime

// feedback이 부르는 조회의 결과예요 (feedback → appointment, #20).
// 비공개 규칙 (A-8)은 여기도 같아요. 레벨은 내 결과 레벨만 있고, 다른 참여자의 레벨을 담을 필드는 두지 않아요.

/**
 * `AppointmentService.findPastAppointments`의 한 줄이에요. feedback이 `GET /feedback/pending`(03 홈 배너, 07-B)에 써요.
 */
data class PastAppointment(
    val appointmentId: Long,
    val title: String,
    val startsAt: OffsetDateTime,
    val status: AppointmentStatus,
    /** 내 결과 레벨(1~5). 07-B의 "나는 Lv N으로 감"이에요. 레벨을 내지 않아 결과가 없으면 null */
    val myLevel: Int?,
    /** 나를 뺀 참여 중인 사람의 닉네임, 참여한 순서예요. 닉네임을 정하기 전인 사람은 빠져요 (#162) */
    val otherNicknames: List<String>,
)

/**
 * `AppointmentService.findFeedbackTargets`의 한 줄이에요. feedback의 피드백 요청 스케줄러가 알림 보낼 사람을 찾아요.
 */
data class FeedbackTarget(
    val appointmentId: Long,
    val title: String,
    /** 참여 중인 사람 전원. 레벨을 내지 않은 사람도 들어 있고, 거절한 사람은 없어요 */
    val userIds: List<Long>,
)
