package com.kkulevel.kkulevel.feature.notifications

/** 알림을 눌렀을 때 갈 화면이에요. 푸시의 `data.screen`과 같은 대응이에요 (#197이 같은 값을 써요) */
sealed interface NotificationTarget {
    /** 05 레벨 입력 (`submitted`) */
    data class LevelInput(val appointmentId: Long) : NotificationTarget

    /** 06 결과 (`result`) */
    data class Result(val appointmentId: Long) : NotificationTarget

    /** 07 피드백 (`feedback_request`) */
    data class Feedback(val appointmentId: Long) : NotificationTarget

    /** 09 친구 (`friend_request`) */
    data object Friends : NotificationTarget

    companion object {
        fun from(
            type: String,
            appointmentId: Long?,
        ): NotificationTarget? =
            when (type) {
                "submitted" -> appointmentId?.let(::LevelInput)
                "result" -> appointmentId?.let(::Result)
                "feedback_request" -> appointmentId?.let(::Feedback)
                "friend_request" -> Friends
                else -> null
            }
    }
}
