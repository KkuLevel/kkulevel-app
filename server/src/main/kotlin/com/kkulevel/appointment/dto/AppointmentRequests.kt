package com.kkulevel.appointment.dto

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
data class CreateAppointmentRequest(
    @field:NotBlank @field:Size(max = TITLE_MAX_LENGTH)
    val title: String,
    val startsAt: OffsetDateTime,
    @field:Size(max = PLACE_MAX_LENGTH)
    val place: String? = null,
)

/**
 * `PATCH /appointments/{id}` (10, 만든 사람만). 수정 화면의 값을 모두 보내요.
 * `place`를 빼거나 비워서 보내면 장소가 지워져요.
 */
data class UpdateAppointmentRequest(
    @field:NotBlank @field:Size(max = TITLE_MAX_LENGTH)
    val title: String,
    val startsAt: OffsetDateTime,
    @field:Size(max = PLACE_MAX_LENGTH)
    val place: String? = null,
)

/** `POST /appointments/join` (04-B). 대소문자는 구분하지 않아요. */
data class JoinAppointmentRequest(
    @field:NotBlank @field:Size(max = INVITE_CODE_MAX_LENGTH)
    val inviteCode: String,
)

/** `PUT /appointments/{id}/my-level` (05). 처음 제출과 수정이 같은 요청이에요. */
data class SubmitLevelRequest(
    @field:Min(1) @field:Max(5)
    val level: Int,
)
