package com.kkulevel.kkulevel.data.model

import kotlinx.serialization.Contextual
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.OffsetDateTime

// 서버 appointment/dto와 같은 모양이에요. 다른 참여자의 레벨은 서버 응답에 없어서 모델에도 없어요 (A-8, A-9).

/** 약속 상태 (A-5) */
@Serializable
enum class AppointmentStatus {
    /** 레벨을 입력받는 중 */
    @SerialName("collecting")
    COLLECTING,

    /** 결과가 나옴 */
    @SerialName("resulted")
    RESULTED,

    /** 만든 사람이 취소함 */
    @SerialName("cancelled")
    CANCELLED,

    /** 끝난 약속. 서버가 아직 이 값으로 바꾸지 않아요 (#139) */
    @SerialName("done")
    DONE,
}

/** 초대 코드로 들어온 사람의 응답 (A-4) */
@Serializable
enum class ParticipantStatus {
    @SerialName("joined")
    JOINED,

    @SerialName("declined")
    DECLINED,
}

/** `GET /appointments`의 한 줄 (03 홈 카드). 취소된 약속은 오지 않아요. */
@Serializable
data class AppointmentSummary(
    @SerialName("id") val id: Long,
    @SerialName("title") val title: String,
    @Contextual @SerialName("starts_at") val startsAt: OffsetDateTime,
    @SerialName("place") val place: String? = null,
    @SerialName("status") val status: AppointmentStatus,
    @SerialName("created_by_me") val createdByMe: Boolean,
    @SerialName("my_submitted") val mySubmitted: Boolean,
    @SerialName("submitted_count") val submittedCount: Int,
    @SerialName("participant_count") val participantCount: Int,
)

/** 참여자 한 명. 레벨 값은 없고 제출 여부만 있어요. */
@Serializable
data class AppointmentParticipant(
    @SerialName("is_me") val isMe: Boolean,
    @SerialName("is_creator") val isCreator: Boolean,
    @SerialName("submitted") val submitted: Boolean,
    // 서버에 아직 없어요 (#162). 올라오면 값이 와요
    @SerialName("nickname") val nickname: String? = null,
)

/** 약속 하나. 상세, 생성, 수정, 참여, 레벨 제출, 결과 내기의 응답이 모두 이 모양이에요. */
@Serializable
data class AppointmentDetail(
    @SerialName("id") val id: Long,
    @SerialName("title") val title: String,
    @Contextual @SerialName("starts_at") val startsAt: OffsetDateTime,
    @SerialName("place") val place: String? = null,
    @SerialName("status") val status: AppointmentStatus,
    @SerialName("invite_code") val inviteCode: String,
    @SerialName("created_by_me") val createdByMe: Boolean,
    @SerialName("my_level") val myLevel: Int? = null,
    @SerialName("submitted_count") val submittedCount: Int,
    @SerialName("participant_count") val participantCount: Int,
    @SerialName("participants") val participants: List<AppointmentParticipant>,
)

/** `GET /appointments/invites/{code}`. 참여하기 전이라 참여자는 인원수만 있어요. */
@Serializable
data class InvitePreview(
    @SerialName("id") val id: Long,
    @SerialName("title") val title: String,
    @Contextual @SerialName("starts_at") val startsAt: OffsetDateTime,
    @SerialName("place") val place: String? = null,
    @SerialName("status") val status: AppointmentStatus,
    @SerialName("participant_count") val participantCount: Int,
    /** 처음 보는 약속이면 null */
    @SerialName("my_status") val myStatus: ParticipantStatus? = null,
)

/** `GET /appointments/{id}/result`. 내 결과만 있어요. */
@Serializable
data class AppointmentResult(
    /** 레벨을 내지 않아 계산에 들어가지 않았으면 null */
    @SerialName("result_level") val resultLevel: Int? = null,
    @SerialName("participant_count") val participantCount: Int,
)

/** `POST /appointments` */
@Serializable
data class CreateAppointmentRequest(
    @SerialName("title") val title: String,
    @Contextual @SerialName("starts_at") val startsAt: OffsetDateTime,
    @SerialName("place") val place: String? = null,
)

/** `PATCH /appointments/{id}`. 값을 모두 보내요. place를 비우면 장소가 지워져요. */
@Serializable
data class UpdateAppointmentRequest(
    @SerialName("title") val title: String,
    @Contextual @SerialName("starts_at") val startsAt: OffsetDateTime,
    @SerialName("place") val place: String? = null,
)

/** `POST /appointments/join` */
@Serializable
data class JoinAppointmentRequest(
    @SerialName("invite_code") val inviteCode: String,
)

/** `PUT /appointments/{id}/my-level` */
@Serializable
data class SubmitLevelRequest(
    @SerialName("level") val level: Int,
)
