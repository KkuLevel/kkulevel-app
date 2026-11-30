package com.kkulevel.appointment.controller

import com.kkulevel.appointment.dto.AppointmentResponse
import com.kkulevel.appointment.dto.AppointmentResultResponse
import com.kkulevel.appointment.dto.AppointmentSummaryResponse
import com.kkulevel.appointment.dto.CreateAppointmentRequest
import com.kkulevel.appointment.dto.InvitePreviewResponse
import com.kkulevel.appointment.dto.JoinAppointmentRequest
import com.kkulevel.appointment.dto.SubmitLevelRequest
import com.kkulevel.appointment.dto.UpdateAppointmentRequest
import com.kkulevel.appointment.service.AppointmentService
import com.kkulevel.common.auth.LoginUser
import com.kkulevel.common.dto.ItemsResponse
import io.swagger.v3.oas.annotations.Operation
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

/** 약속 (03 홈, 04 생성, 04-B 초대 수락, 05 레벨 입력, 05-B 대기, 10 상세). */
@RestController
@RequestMapping("/appointments")
class AppointmentController(
    private val appointmentService: AppointmentService,
) {
    @Operation(
        summary = "약속 만들기",
        description = "만든 사람도 참여자가 되고, 응답의 invite_code를 공유해요. 기준 착장 평가(스케일)가 없으면 409 SCALE_REQUIRED예요.",
    )
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun create(
        @LoginUser userId: Long,
        @Valid @RequestBody request: CreateAppointmentRequest,
    ): AppointmentResponse = appointmentService.create(userId, request)

    @Operation(summary = "내 약속 목록", description = "참여 중인 약속을 시작 시각 순으로. 취소된 약속은 빠져요.")
    @GetMapping
    fun list(
        @LoginUser userId: Long,
    ): ItemsResponse<AppointmentSummaryResponse> = ItemsResponse(appointmentService.list(userId))

    @Operation(summary = "약속 상세", description = "참여 중인 사람만. 레벨은 내 것(my_level)만 있어요.")
    @GetMapping("/{id}")
    fun get(
        @LoginUser userId: Long,
        @PathVariable id: Long,
    ): AppointmentResponse = appointmentService.get(userId, id)

    @Operation(
        summary = "약속 수정",
        description = "만든 사람만. 수정 화면의 이름·일시·장소를 모두 보내요. 취소된 약속이면 409 APPOINTMENT_ALREADY_CANCELLED예요.",
    )
    @PatchMapping("/{id}")
    fun update(
        @LoginUser userId: Long,
        @PathVariable id: Long,
        @Valid @RequestBody request: UpdateAppointmentRequest,
    ): AppointmentResponse = appointmentService.update(userId, id, request)

    @Operation(summary = "약속 취소", description = "만든 사람만. 이미 취소했으면 409 APPOINTMENT_ALREADY_CANCELLED예요.")
    @PostMapping("/{id}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun cancel(
        @LoginUser userId: Long,
        @PathVariable id: Long,
    ) = appointmentService.cancel(userId, id)

    @Operation(summary = "초대 코드로 미리보기", description = "참여 전에 보는 약속 정보와 인원수예요.")
    @GetMapping("/invites/{inviteCode}")
    fun getInvite(
        @LoginUser userId: Long,
        @PathVariable inviteCode: String,
    ): InvitePreviewResponse = appointmentService.getInvite(userId, inviteCode)

    @Operation(
        summary = "초대 코드로 참여",
        description =
            "이미 참여 중이면 그대로 돌려줘요. 레벨을 입력받는 중인 약속이 아니면 409 APPOINTMENT_NOT_COLLECTING, " +
                "기준 착장 평가(스케일)가 없으면 409 SCALE_REQUIRED예요. 상태 코드가 같아서 error.code로 나눠요. " +
                "약속 상태를 먼저 봐서, 둘 다 해당하면 APPOINTMENT_NOT_COLLECTING이에요.",
    )
    @PostMapping("/join")
    fun join(
        @LoginUser userId: Long,
        @Valid @RequestBody request: JoinAppointmentRequest,
    ): AppointmentResponse = appointmentService.join(userId, request.inviteCode)

    @Operation(
        summary = "초대 거절",
        description =
            "미리보기에서 거절해요. 레벨을 입력받는 중인 약속이 아니면 409 APPOINTMENT_NOT_COLLECTING, " +
                "이미 참여 중이면 409 APPOINTMENT_ALREADY_JOINED예요.",
    )
    @PostMapping("/{id}/decline")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun decline(
        @LoginUser userId: Long,
        @PathVariable id: Long,
    ) = appointmentService.decline(userId, id)

    @Operation(
        summary = "내 레벨 제출·수정",
        description =
            "참여 중인 사람이 2명 이상이고 전원이 내면 바로 결과가 나와요. " +
                "결과가 나왔거나 취소된 약속이면 409 APPOINTMENT_NOT_COLLECTING이에요.",
    )
    @PutMapping("/{id}/my-level")
    fun submitLevel(
        @LoginUser userId: Long,
        @PathVariable id: Long,
        @Valid @RequestBody request: SubmitLevelRequest,
    ): AppointmentResponse = appointmentService.submitLevel(userId, id, request.level)

    @Operation(
        summary = "결과 내기",
        description =
            "만든 사람만. 제출한 사람만으로 결과를 내요. 레벨을 입력받는 중이 아니면 409 APPOINTMENT_NOT_COLLECTING, " +
                "제출한 사람이 2명보다 적으면 409 APPOINTMENT_TOO_FEW_SUBMISSIONS, " +
                "제출한 사람 중 스케일이 없는 사람이 있으면 404 SCALE_NOT_FOUND이고 약속은 그대로예요.",
    )
    @PostMapping("/{id}/close")
    fun close(
        @LoginUser userId: Long,
        @PathVariable id: Long,
    ): AppointmentResponse = appointmentService.close(userId, id)

    @Operation(
        summary = "내 결과",
        description = "참여 중인 사람만. 내 결과 레벨과 계산에 들어간 인원이에요. 결과 전이면 409 APPOINTMENT_NOT_RESULTED예요.",
    )
    @GetMapping("/{id}/result")
    fun getResult(
        @LoginUser userId: Long,
        @PathVariable id: Long,
    ): AppointmentResultResponse = appointmentService.getResult(userId, id)
}
