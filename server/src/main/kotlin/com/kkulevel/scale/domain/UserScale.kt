package com.kkulevel.scale.domain

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.OffsetDateTime

@Entity
@Table(name = "user_scales")
class UserScale(
    @Id
    val userId: Long,
    @Column(nullable = false)
    var a: Double,
    @Column(nullable = false)
    var b: Double,
    @Column(nullable = false)
    var feedbackOffset: Double = 0.0,
    @Column(nullable = false)
    var updatedAt: OffsetDateTime,
) {
    /**
     * 재평가로 다시 학습한 a, b로 덮어써요 (S-7).
     * 피드백 보정값을 유지할지 0으로 되돌릴지(F-12)는 #35에서 정하는 중이라 지금은 그대로 둬요.
     */
    fun refit(
        a: Double,
        b: Double,
        now: OffsetDateTime,
    ) {
        this.a = a
        this.b = b
        this.updatedAt = now
    }

    /** 피드백을 피드백 보정값에 반영해요. a와 b는 바꾸지 않아요 (F-4). */
    fun applyFeedback(
        answer: FeedbackAnswer,
        now: OffsetDateTime,
    ) {
        this.feedbackOffset = answer.nextOffset(feedbackOffset)
        this.updatedAt = now
    }
}
