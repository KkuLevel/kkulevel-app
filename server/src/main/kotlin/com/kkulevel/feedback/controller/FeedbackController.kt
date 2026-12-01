package com.kkulevel.feedback.controller

import com.kkulevel.common.auth.LoginUser
import com.kkulevel.common.dto.ItemsResponse
import com.kkulevel.common.error.ErrorResponse
import com.kkulevel.feedback.dto.FeedbackResponse
import com.kkulevel.feedback.dto.PendingFeedbackResponse
import com.kkulevel.feedback.dto.SubmitFeedbackRequest
import com.kkulevel.feedback.service.FeedbackService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

/** 약속 후 피드백 (07-B, 03 홈 배너). */
@RestController
@RequestMapping("/feedback")
class FeedbackController(
    private val feedbackService: FeedbackService,
) {
    @Operation(
        summary = "약속 후 피드백 남기기",
        description = "내가 참여했고 결과가 나온 지난 약속에만 남길 수 있어요. 약속 하나에 한 번만 돼요. 저장하면 내 스케일의 피드백 보정값에 반영해요.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "201", description = "저장함"),
        ApiResponse(
            responseCode = "400",
            description = "`INVALID_REQUEST`: appointment_id가 없거나 answer가 more/similar/less가 아님",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "403",
            description = "`FEEDBACK_NOT_ALLOWED`: 피드백을 남길 수 없는 약속 (남의 약속, 결과 전, 시작 전, 없는 약속)",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "404",
            description = "`SCALE_NOT_FOUND`: 내 스케일이 없음 (기준 착장 평가 전). 피드백은 저장되지 않아요",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "409",
            description = "`FEEDBACK_ALREADY_SUBMITTED`: 이 약속에 이미 피드백을 남김",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
    )
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun submit(
        @LoginUser userId: Long,
        @Valid @RequestBody request: SubmitFeedbackRequest,
    ): FeedbackResponse = feedbackService.submit(userId, request.appointmentId, request.answer)

    @Operation(
        summary = "피드백을 남길 지난 약속",
        description = "내가 참여했고 결과가 나온 지난 약속 중 아직 피드백을 남기지 않은 것을 최근 순으로 돌려줘요. my_level은 내 결과 레벨이에요.",
    )
    @GetMapping("/pending")
    fun pending(
        @LoginUser userId: Long,
    ): ItemsResponse<PendingFeedbackResponse> = ItemsResponse(feedbackService.findPending(userId))
}
