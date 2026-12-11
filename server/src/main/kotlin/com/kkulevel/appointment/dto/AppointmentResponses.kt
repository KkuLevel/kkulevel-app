package com.kkulevel.appointment.dto

import com.kkulevel.appointment.domain.AppointmentStatus
import com.kkulevel.appointment.domain.ParticipantStatus
import io.swagger.v3.oas.annotations.media.Schema
import java.time.OffsetDateTime

// 비공개 규칙 (A-8): 다른 참여자의 selected_level은 어떤 응답에도 넣지 않아요.
// 화면에서 숨기는 걸로는 부족해서 아래 DTO에는 그 값을 담을 필드 자체를 두지 않아요.
// 레벨 값은 내 것(my_level)만 있고, 참여자 목록에는 제출 여부(submitted)만 있어요.

private const val STATUS_DESCRIPTION =
    "약속 상태. collecting: 레벨을 입력받는 중, resulted: 결과가 나옴, cancelled: 만든 사람이 취소함, done: 끝난 약속 (지금은 이 값으로 바뀌지 않아요, #139)"

/** `GET /appointments/{id}` 등 약속 하나를 돌려주는 응답 (05, 05-B, 10). */
@Schema(description = "약속 하나 (05, 05-B, 10). 다른 참여자의 선택 레벨은 담지 않아요")
data class AppointmentResponse(
    @field:Schema(description = "약속 id", example = "7")
    val id: Long,
    @field:Schema(description = "약속 이름", example = "토요일 성수 브런치")
    val title: String,
    @field:Schema(description = "약속 시작 시각", example = "2026-12-06T11:30:00+09:00")
    val startsAt: OffsetDateTime,
    @field:Schema(description = "장소. 정하지 않았으면 null", nullable = true, example = "성수동 카페")
    val place: String?,
    @field:Schema(description = STATUS_DESCRIPTION, example = "collecting")
    val status: AppointmentStatus,
    @field:Schema(description = "초대 코드 6자리. 받은 사람이 04-B에서 이 코드로 참여해요", example = "MV4KZ8")
    val inviteCode: String,
    @field:Schema(description = "내가 만든 약속인지. 수정·취소·결과 내기는 만든 사람만 해요")
    val createdByMe: Boolean,
    @field:Schema(description = "내가 고른 선택 레벨(1~5). 아직 제출하지 않았으면 null", nullable = true, example = "3")
    val myLevel: Int?,
    @field:Schema(description = "참여 중인 사람 중 레벨을 낸 인원", example = "2")
    val submittedCount: Int,
    @field:Schema(description = "참여 중인 인원. 거절한 사람은 빠져요", example = "3")
    val participantCount: Int,
    @field:Schema(description = "참여 중인 사람을 참여한 순서로. 레벨 값은 없고 제출 여부만 있어요")
    val participants: List<ParticipantResponse>,
)

/** 참여자 현황 (05, 05-B, 10). 레벨 값은 없고 닉네임과 제출했는지만 있어요 (A-8). */
@Schema(description = "참여자 한 명의 현황 (05, 05-B, 10). 레벨 값은 없고 닉네임과 제출 여부만 있어요")
data class ParticipantResponse(
    @field:Schema(description = "나인지")
    val isMe: Boolean,
    @field:Schema(description = "약속을 만든 사람인지")
    val isCreator: Boolean,
    @field:Schema(description = "레벨을 냈는지")
    val submitted: Boolean,
    @field:Schema(description = "닉네임. 닉네임을 정하기 전인 사용자(소셜 가입 뒤 01-C 전)면 null", nullable = true, example = "민지")
    val nickname: String?,
)

/** `GET /appointments`의 한 줄 (03 홈 카드). */
@Schema(description = "내 약속 목록의 한 줄 (03 홈 카드)")
data class AppointmentSummaryResponse(
    @field:Schema(description = "약속 id", example = "7")
    val id: Long,
    @field:Schema(description = "약속 이름", example = "토요일 성수 브런치")
    val title: String,
    @field:Schema(description = "약속 시작 시각", example = "2026-12-06T11:30:00+09:00")
    val startsAt: OffsetDateTime,
    @field:Schema(description = "장소. 정하지 않았으면 null", nullable = true, example = "성수동 카페")
    val place: String?,
    @field:Schema(description = "$STATUS_DESCRIPTION. 취소된 약속은 목록에 오지 않아요", example = "collecting")
    val status: AppointmentStatus,
    @field:Schema(description = "내가 만든 약속인지")
    val createdByMe: Boolean,
    @field:Schema(description = "내가 레벨을 냈는지")
    val mySubmitted: Boolean,
    @field:Schema(description = "참여 중인 사람 중 레벨을 낸 인원", example = "2")
    val submittedCount: Int,
    @field:Schema(description = "참여 중인 인원. 거절한 사람은 빠져요", example = "3")
    val participantCount: Int,
)

/** `GET /appointments/invites/{invite_code}` (04-B 미리보기). 참여하기 전이라 참여자 정보는 인원수만 있어요. */
@Schema(description = "초대 코드로 본 약속 미리보기 (04-B). 참여하기 전이라 참여자 정보는 인원수만 있어요")
data class InvitePreviewResponse(
    @field:Schema(description = "약속 id. 거절할 때 써요", example = "7")
    val id: Long,
    @field:Schema(description = "약속 이름", example = "토요일 성수 브런치")
    val title: String,
    @field:Schema(description = "약속 시작 시각", example = "2026-12-06T11:30:00+09:00")
    val startsAt: OffsetDateTime,
    @field:Schema(description = "장소. 정하지 않았으면 null", nullable = true, example = "성수동 카페")
    val place: String?,
    @field:Schema(description = "$STATUS_DESCRIPTION. collecting일 때만 참여·거절할 수 있어요", example = "collecting")
    val status: AppointmentStatus,
    @field:Schema(description = "참여 중인 인원. 거절한 사람은 빠져요", example = "3")
    val participantCount: Int,
    @field:Schema(
        description = "이 약속에 대한 내 응답. joined: 이미 참여 중, declined: 거절함, 처음 보는 약속이면 null",
        nullable = true,
        example = "joined",
    )
    val myStatus: ParticipantStatus?,
)

/**
 * `GET /appointments/{id}/result` (06). 결과는 내 것만 있어요 (A-9).
 * 결과 레벨은 각자 자기 스케일로 되돌린 값이라 사람마다 다를 수 있어서, 다른 참여자의 결과 레벨도 담지 않아요.
 */
@Schema(description = "내 결과 (06). 결과 레벨은 각자 자기 스케일로 되돌린 값이라 다른 참여자의 결과는 담지 않아요")
data class AppointmentResultResponse(
    @field:Schema(description = "내 결과 레벨(1~5). 레벨을 내지 않아 계산에 들어가지 않았으면 null", nullable = true, example = "4")
    val resultLevel: Int?,
    @field:Schema(description = "결과 계산에 들어간 인원. 전원이 제출했으면 참여 인원과 같아요", example = "3")
    val participantCount: Int,
)
