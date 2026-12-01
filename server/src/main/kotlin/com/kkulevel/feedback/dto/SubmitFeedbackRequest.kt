package com.kkulevel.feedback.dto

import com.kkulevel.feedback.domain.FeedbackAnswer
import io.swagger.v3.oas.annotations.media.Schema

/** `POST /feedback` (07-B). 약속 하나에 한 번만 보낼 수 있어요. */
@Schema(description = "약속 후 피드백")
data class SubmitFeedbackRequest(
    @field:Schema(description = "피드백을 남길 약속 id", example = "7")
    val appointmentId: Long,
    @field:Schema(
        description = "상대들이 나보다 더(more)/비슷하게(similar)/덜(less) 꾸몄는지",
        allowableValues = ["more", "similar", "less"],
        example = "more",
    )
    val answer: FeedbackAnswer,
)
