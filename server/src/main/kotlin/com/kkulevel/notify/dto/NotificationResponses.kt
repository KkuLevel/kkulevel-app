package com.kkulevel.notify.dto

import com.kkulevel.notify.domain.Notification
import com.kkulevel.notify.domain.NotificationSetting
import io.swagger.v3.oas.annotations.media.Schema
import java.time.OffsetDateTime

/** `GET /notifications`의 한 줄이에요 (11 알림). 푸시로 보낸 문구를 그대로 돌려줘요. */
@Schema(description = "받은 알림 하나")
data class NotificationResponse(
    @field:Schema(description = "알림 id", example = "31")
    val id: Long,
    @field:Schema(
        description = "알림 종류. 푸시 data.type과 같아요. 눌렀을 때 갈 화면도 푸시와 같아요",
        allowableValues = ["submitted", "result", "feedback_request", "friend_request"],
        example = "result",
    )
    val type: String,
    @field:Schema(description = "알림이 생긴 약속 id. 친구 요청(friend_request)은 약속이 없어서 null", example = "7", nullable = true)
    val appointmentId: Long?,
    @field:Schema(description = "푸시 제목", example = "결과가 나왔어요")
    val title: String,
    @field:Schema(description = "푸시 본문", example = "'토요일 성수 브런치' 꾸밈 레벨을 확인해 보세요")
    val body: String,
    @field:Schema(description = "알림을 만든 시각", example = "2026-12-12T21:05:00+09:00")
    val createdAt: OffsetDateTime,
    @field:Schema(description = "읽은 시각. 안 읽었으면 null", example = "2026-12-12T21:10:00+09:00", nullable = true)
    val readAt: OffsetDateTime?,
) {
    companion object {
        fun from(notification: Notification) =
            NotificationResponse(
                id = notification.id,
                type = notification.type.value,
                appointmentId = notification.appointmentId,
                title = notification.title,
                body = notification.body,
                createdAt = notification.createdAt,
                readAt = notification.readAt,
            )
    }
}

/** `GET`·`PATCH /users/me/notification-settings`의 응답이에요 (12 설정). 네 값이 항상 모두 와요. */
@Schema(description = "푸시 종류별 수신 설정. 끈 종류는 푸시만 오지 않고 알림 목록에는 남아요")
data class NotificationSettingsResponse(
    @field:Schema(description = "누군가 레벨을 입력했을 때 푸시", example = "true")
    val submitted: Boolean,
    @field:Schema(description = "결과가 나왔을 때 푸시", example = "true")
    val result: Boolean,
    @field:Schema(description = "약속 다음 날 피드백 요청 푸시", example = "true")
    val feedbackRequest: Boolean,
    @field:Schema(description = "누가 나에게 친구 요청을 보냈을 때 푸시", example = "true")
    val friendRequest: Boolean,
) {
    companion object {
        /** 한 번도 바꾸지 않은 사용자의 값이에요 */
        val DEFAULT = NotificationSettingsResponse(submitted = true, result = true, feedbackRequest = true, friendRequest = true)

        fun from(setting: NotificationSetting) =
            NotificationSettingsResponse(
                submitted = setting.submitted,
                result = setting.result,
                feedbackRequest = setting.feedbackRequest,
                friendRequest = setting.friendRequest,
            )
    }
}
