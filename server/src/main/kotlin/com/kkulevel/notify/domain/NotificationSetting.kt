package com.kkulevel.notify.domain

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.OffsetDateTime

/**
 * 푸시 종류별 수신 설정이에요 (12 설정). 사용자마다 한 줄이고, 줄이 없으면 모두 켠 것으로 봐요.
 * 끈 종류는 푸시만 보내지 않고 `notifications` 기록은 남겨요 (11 목록에는 보여요).
 */
@Entity
@Table(name = "notification_settings")
class NotificationSetting(
    @Id
    val userId: Long,
    @Column(nullable = false)
    var submitted: Boolean = true,
    @Column(nullable = false)
    var result: Boolean = true,
    @Column(nullable = false)
    var feedbackRequest: Boolean = true,
    @Column(nullable = false)
    var friendRequest: Boolean = true,
    @Column(nullable = false)
    var updatedAt: OffsetDateTime,
) {
    fun isEnabled(type: NotificationType): Boolean =
        when (type) {
            NotificationType.SUBMITTED -> submitted
            NotificationType.RESULT -> result
            NotificationType.FEEDBACK_REQUEST -> feedbackRequest
            NotificationType.FRIEND_REQUEST -> friendRequest
        }

    /** null인 값은 그대로 둬요 (PATCH) */
    fun update(
        submitted: Boolean?,
        result: Boolean?,
        feedbackRequest: Boolean?,
        friendRequest: Boolean?,
        now: OffsetDateTime,
    ) {
        submitted?.let { this.submitted = it }
        result?.let { this.result = it }
        feedbackRequest?.let { this.feedbackRequest = it }
        friendRequest?.let { this.friendRequest = it }
        this.updatedAt = now
    }
}
