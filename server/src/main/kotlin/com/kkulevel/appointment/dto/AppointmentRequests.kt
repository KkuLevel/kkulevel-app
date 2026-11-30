package com.kkulevel.appointment.dto

import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.time.OffsetDateTime

/** 컬럼 길이와 같아요 (V7__create_appointments.sql) */
const val TITLE_MAX_LENGTH = 50
const val PLACE_MAX_LENGTH = 100
const val INVITE_CODE_MAX_LENGTH = 16

/** `POST /appointments` (04). 이름과 일시는 필수, 장소는 선택이에요 (A-2). */
@Schema(description = "약속 만들기 (04)")
data class CreateAppointmentRequest(
    @field:Schema(description = "약속 이름. 공백만 있으면 안 되고 앞뒤 공백은 지워서 저장해요", maxLength = TITLE_MAX_LENGTH, example = "토요일 성수 브런치")
    @field:NotBlank
    @field:Size(max = TITLE_MAX_LENGTH)
    val title: String,
    @field:Schema(description = "약속 시작 시각. 시간대를 포함해요", example = "2026-12-06T11:30:00+09:00")
    val startsAt: OffsetDateTime,
    @field:Schema(
        description = "장소 (선택). 빼거나 공백만 보내면 장소 없이 저장해요",
        maxLength = PLACE_MAX_LENGTH,
        nullable = true,
        example = "성수동 카페",
    )
    @field:Size(max = PLACE_MAX_LENGTH)
    val place: String? = null,
)

/**
 * `PATCH /appointments/{id}` (10, 만든 사람만). 수정 화면의 값을 모두 보내요.
 * `place`를 빼거나 비워서 보내면 장소가 지워져요.
 */
@Schema(description = "약속 수정 (10, 만든 사람만). 수정 화면의 값을 모두 보내요")
data class UpdateAppointmentRequest(
    @field:Schema(description = "약속 이름. 공백만 있으면 안 되고 앞뒤 공백은 지워서 저장해요", maxLength = TITLE_MAX_LENGTH, example = "토요일 성수 브런치")
    @field:NotBlank
    @field:Size(max = TITLE_MAX_LENGTH)
    val title: String,
    @field:Schema(description = "약속 시작 시각. 시간대를 포함해요", example = "2026-12-06T11:30:00+09:00")
    val startsAt: OffsetDateTime,
    @field:Schema(
        description = "장소. 빼거나 공백만 보내면 기존 장소가 지워져요",
        maxLength = PLACE_MAX_LENGTH,
        nullable = true,
        example = "성수동 카페",
    )
    @field:Size(max = PLACE_MAX_LENGTH)
    val place: String? = null,
)

/** `POST /appointments/join` (04-B). 대소문자는 구분하지 않아요. */
@Schema(description = "초대 코드로 참여 (04-B)")
data class JoinAppointmentRequest(
    @field:Schema(description = "초대 코드. 앞뒤 공백은 무시하고 대소문자는 구분하지 않아요", maxLength = INVITE_CODE_MAX_LENGTH, example = "MV4KZ8")
    @field:NotBlank
    @field:Size(max = INVITE_CODE_MAX_LENGTH)
    val inviteCode: String,
)

/** `PUT /appointments/{id}/my-level` (05). 처음 제출과 수정이 같은 요청이에요. */
@Schema(description = "내 선택 레벨 제출·수정 (05, 05-B). 처음 제출과 수정이 같은 요청이에요")
data class SubmitLevelRequest(
    @field:Schema(description = "내가 고른 레벨(1~5). 다른 참여자에게는 공개되지 않아요", minimum = "1", maximum = "5", example = "3")
    @field:Min(1)
    @field:Max(5)
    val level: Int,
)
