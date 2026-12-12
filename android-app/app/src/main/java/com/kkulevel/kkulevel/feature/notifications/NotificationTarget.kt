package com.kkulevel.kkulevel.feature.notifications

import com.kkulevel.kkulevel.navigation.KkuRoute
import com.kkulevel.kkulevel.push.pushDestination

/**
 * 알림을 눌렀을 때 갈 곳이에요.
 * 약속 알림(05/06/07)은 푸시와 같은 [pushDestination]으로 정해서, 양수 id만 받는 규칙과 화면 대응을 한 곳에 둬요
 */
sealed interface NotificationTarget {
    /** 05 레벨 입력(`submitted`), 06 결과(`result`), 07 피드백(`feedback_request`) */
    data class Route(val route: KkuRoute) : NotificationTarget

    /** 09 친구 (`friend_request`). 친구 탭이라 [KkuRoute]가 아닌 탭 전환으로 열어요 */
    data object Friends : NotificationTarget

    companion object {
        fun from(
            type: String,
            appointmentId: Long?,
        ): NotificationTarget? {
            val screen =
                when (type) {
                    "submitted" -> "level_input"
                    "result" -> "result"
                    "feedback_request" -> "feedback"
                    "friend_request" -> return Friends
                    else -> return null
                }
            return pushDestination(screen, appointmentId?.toString())?.let(::Route)
        }
    }
}
