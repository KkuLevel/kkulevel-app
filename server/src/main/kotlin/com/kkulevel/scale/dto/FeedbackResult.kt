package com.kkulevel.scale.dto

import com.kkulevel.scale.domain.UserScale
import java.time.OffsetDateTime

/** `ScaleService.applyFeedback`의 결과예요 (internal-api §4). */
data class FeedbackResult(
    val userId: Long,
    val feedbackOffset: Double,
    val updatedAt: OffsetDateTime,
) {
    companion object {
        fun from(scale: UserScale) =
            FeedbackResult(
                userId = scale.userId,
                feedbackOffset = scale.feedbackOffset,
                updatedAt = scale.updatedAt,
            )
    }
}
