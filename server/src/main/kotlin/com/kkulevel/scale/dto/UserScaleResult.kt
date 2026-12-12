package com.kkulevel.scale.dto

import com.kkulevel.scale.domain.UserScale
import java.time.OffsetDateTime

/** `ScaleService.fit`의 결과예요 (internal-api §1). */
data class UserScaleResult(
    val userId: Long,
    val a: Double,
    val b: Double,
    val feedbackOffset: Double,
    val updatedAt: OffsetDateTime,
) {
    companion object {
        fun from(scale: UserScale) =
            UserScaleResult(
                userId = scale.userId,
                a = scale.a,
                b = scale.b,
                feedbackOffset = scale.feedbackOffset,
                updatedAt = scale.updatedAt,
            )
    }
}
