package com.kkulevel.kkulevel.feature.notifications.data

import com.kkulevel.kkulevel.feature.notifications.NotificationTarget
import kotlinx.serialization.Contextual
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.OffsetDateTime

/**
 * `GET /notifications`의 한 줄이에요 (서버 `notifications` 테이블).
 *
 * `type`은 서버가 새 값을 추가해도 파싱이 깨지지 않게 문자열로 받아요. 모르는 값은 [target]이 null이에요.
 */
@Serializable
data class NotificationItem(
    @SerialName("id") val id: Long,
    /** `submitted`, `result`, `feedback_request`. `friend_request`는 서버에 아직 없어요 (가정) */
    @SerialName("type") val type: String,
    /** 약속과 상관없는 알림(친구 요청)은 null */
    @SerialName("appointment_id") val appointmentId: Long? = null,
    @SerialName("title") val title: String,
    @SerialName("body") val body: String,
    @Contextual @SerialName("created_at") val createdAt: OffsetDateTime,
    /** 읽은 시각. 안 읽었으면 null */
    @Contextual @SerialName("read_at") val readAt: OffsetDateTime? = null,
) {
    val isUnread: Boolean get() = readAt == null

    /** 눌렀을 때 갈 화면. 모르는 type이거나 필요한 appointment_id가 없으면 null */
    val target: NotificationTarget? get() = NotificationTarget.from(type, appointmentId)
}

/** `GET /notifications` 응답. 최신순이에요 */
@Serializable
data class NotificationListResponse(
    @SerialName("items") val items: List<NotificationItem>,
)
