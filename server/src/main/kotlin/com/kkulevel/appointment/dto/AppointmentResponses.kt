package com.kkulevel.appointment.dto

import com.kkulevel.appointment.domain.AppointmentStatus
import com.kkulevel.appointment.domain.ParticipantStatus
import java.time.OffsetDateTime

// 비공개 규칙 (A-8): 다른 참여자의 selected_level은 어떤 응답에도 넣지 않아요.
// 화면에서 숨기는 걸로는 부족해서 아래 DTO에는 그 값을 담을 필드 자체를 두지 않아요.
// 레벨 값은 내 것(my_level)만 있고, 참여자 목록에는 제출 여부(submitted)만 있어요.

/** `GET /appointments/{id}` 등 약속 하나를 돌려주는 응답 (05, 05-B, 10). */
data class AppointmentResponse(
    val id: Long,
    val title: String,
    val startsAt: OffsetDateTime,
    val place: String?,
    val status: AppointmentStatus,
    val inviteCode: String,
    val createdByMe: Boolean,
    /** 내가 고른 선택 레벨. 아직 제출하지 않았으면 null */
    val myLevel: Int?,
    val submittedCount: Int,
    val participantCount: Int,
    /** 참여 중인 사람만, 참여한 순서로 */
    val participants: List<ParticipantResponse>,
)

/** 참여자 현황 (05). 레벨 값은 없고 제출했는지만 있어요. */
data class ParticipantResponse(
    val isMe: Boolean,
    val isCreator: Boolean,
    val submitted: Boolean,
)

/** `GET /appointments`의 한 줄 (03 홈 카드). */
data class AppointmentSummaryResponse(
    val id: Long,
    val title: String,
    val startsAt: OffsetDateTime,
    val place: String?,
    val status: AppointmentStatus,
    val createdByMe: Boolean,
    val mySubmitted: Boolean,
    val submittedCount: Int,
    val participantCount: Int,
)

/** `GET /appointments/invites/{invite_code}` (04-B 미리보기). 참여하기 전이라 참여자 정보는 인원수만 있어요. */
data class InvitePreviewResponse(
    val id: Long,
    val title: String,
    val startsAt: OffsetDateTime,
    val place: String?,
    val status: AppointmentStatus,
    val participantCount: Int,
    /** 내가 이 약속에 이미 응답했으면 `joined` 또는 `declined`, 처음이면 null */
    val myStatus: ParticipantStatus?,
)
