package com.kkulevel.notify.domain

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.OffsetDateTime

/** 받는 사람 한 명당 한 줄이에요. 저장은 `NotifyService.send`로만 해요. */
@Entity
@Table(name = "notifications")
class Notification(
    @Column(nullable = false)
    val userId: Long,
    @Column(nullable = false)
    val type: NotificationType,
    @Column(nullable = false)
    val appointmentId: Long,
    @Column(nullable = false)
    val title: String,
    @Column(nullable = false)
    val body: String,
    @Column(nullable = false)
    val createdAt: OffsetDateTime,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0

    /** 읽은 시각. 알림 목록(11 화면, 확장)에서 채워요 */
    var readAt: OffsetDateTime? = null
        protected set

    /** 이미 읽었으면 처음 읽은 시각을 그대로 둬요 */
    fun markRead(now: OffsetDateTime) {
        if (readAt == null) readAt = now
    }
}
