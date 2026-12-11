package com.kkulevel.feedback.dto

import com.kkulevel.feedback.domain.AppointmentFeedback
import com.kkulevel.feedback.domain.FeedbackAnswer
import io.swagger.v3.oas.annotations.media.Schema
import java.time.OffsetDateTime

/** `POST /feedback`의 응답. 저장한 피드백이에요. */
@Schema(description = "저장한 피드백")
data class FeedbackResponse(
    @field:Schema(description = "약속 id", example = "7")
    val appointmentId: Long,
    @field:Schema(description = "남긴 답", allowableValues = ["more", "similar", "less"], example = "more")
    val answer: FeedbackAnswer,
    @field:Schema(description = "남긴 시각", example = "2026-11-22T10:05:00+09:00")
    val createdAt: OffsetDateTime,
) {
    companion object {
        fun from(feedback: AppointmentFeedback) =
            FeedbackResponse(
                appointmentId = feedback.appointmentId,
                answer = feedback.answer,
                createdAt = feedback.createdAt,
            )
    }
}

/** `GET /feedback/pending`의 한 줄. 피드백을 아직 남기지 않은 지난 약속이에요 (03 홈 배너, 07-B). */
@Schema(description = "피드백을 아직 남기지 않은 지난 약속")
data class PendingFeedbackResponse(
    @field:Schema(description = "약속 id", example = "7")
    val appointmentId: Long,
    @field:Schema(description = "약속 이름", example = "토요일 성수 브런치")
    val title: String,
    @field:Schema(description = "약속 시작 시각", example = "2026-11-21T11:30:00+09:00")
    val startsAt: OffsetDateTime,
    @field:Schema(description = "약속 상태. 결과가 나온 약속만 와요", allowableValues = ["resulted", "done"], example = "resulted")
    val status: String,
    @field:Schema(description = "내 결과 레벨(1~5). 레벨을 내지 않아 결과가 없으면 null", example = "4", nullable = true)
    val myLevel: Int?,
    @field:Schema(description = "나를 뺀 참여자 닉네임, 참여한 순서예요. 닉네임을 정하기 전인 사람은 빠져요")
    val otherNicknames: List<String>,
)
