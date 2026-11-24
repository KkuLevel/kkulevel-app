package com.kkulevel.notify.dto

import com.kkulevel.notify.domain.NotificationType

/**
 * `NotifyService.send`에 넘기는 "무엇이 일어났는지"예요 (#19).
 * 호출하는 쪽은 상황에 맞는 클래스와 값만 고르고, 문구와 이동 화면은 notify가 정해요.
 * 문구를 바꿀 때는 이 파일만 고치면 돼요.
 */
sealed interface NotificationContent {
    val type: NotificationType
    val title: String
    val body: String

    /** 누군가 레벨을 입력함. 받는 사람: 다른 참여자 */
    data class Submitted(
        val appointmentTitle: String,
        val submittedCount: Int,
        val totalCount: Int,
    ) : NotificationContent {
        override val type = NotificationType.SUBMITTED
        override val title get() = "레벨 입력 $submittedCount/$totalCount"
        override val body get() = "'$appointmentTitle'에 누군가 레벨을 입력했어요"
    }

    /** 전원 제출로 결과가 나옴. 받는 사람: 참여자 전원 */
    data class Result(
        val appointmentTitle: String,
    ) : NotificationContent {
        override val type = NotificationType.RESULT
        override val title get() = "결과가 나왔어요"
        override val body get() = "'$appointmentTitle' 꾸밈 레벨을 확인해 보세요"
    }

    /** 약속 다음 날 오전 피드백 요청 (07-A). 받는 사람: 참여자 전원 */
    data class FeedbackRequest(
        val appointmentTitle: String,
    ) : NotificationContent {
        override val type = NotificationType.FEEDBACK_REQUEST
        override val title get() = "어제 약속은 어땠어요?"
        override val body get() = "'$appointmentTitle'에서 만난 사람들이 나보다 더 꾸몄는지 알려 주세요"
    }
}
