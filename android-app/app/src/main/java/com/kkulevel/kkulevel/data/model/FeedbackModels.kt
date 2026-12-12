package com.kkulevel.kkulevel.data.model

import kotlinx.serialization.Contextual
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.OffsetDateTime

/** "만나 보니, 상대는 나보다…" (F-2) */
@Serializable
enum class FeedbackAnswer {
    @SerialName("more")
    MORE,

    @SerialName("similar")
    SIMILAR,

    @SerialName("less")
    LESS,
}

/** `GET /feedback/pending`의 한 줄. 피드백을 아직 남기지 않은 지난 약속이에요. */
@Serializable
data class PendingFeedback(
    @SerialName("appointment_id") val appointmentId: Long,
    @SerialName("title") val title: String,
    @Contextual @SerialName("starts_at") val startsAt: OffsetDateTime,
    /** resulted나 done만 와요 */
    @SerialName("status") val status: AppointmentStatus,
    /** 내 결과 레벨. 레벨을 내지 않아 결과가 없으면 null */
    @SerialName("my_level") val myLevel: Int? = null,
    /** 나를 뺀 참여자 닉네임. users 연동 전에는 빈 목록이에요 */
    @SerialName("other_nicknames") val otherNicknames: List<String> = emptyList(),
)

/** `POST /feedback` */
@Serializable
data class SubmitFeedbackRequest(
    @SerialName("appointment_id") val appointmentId: Long,
    @SerialName("answer") val answer: FeedbackAnswer,
)

/** `POST /feedback`의 응답. 저장한 피드백이에요. */
@Serializable
data class FeedbackResponse(
    @SerialName("appointment_id") val appointmentId: Long,
    @SerialName("answer") val answer: FeedbackAnswer,
    @Contextual @SerialName("created_at") val createdAt: OffsetDateTime,
)
