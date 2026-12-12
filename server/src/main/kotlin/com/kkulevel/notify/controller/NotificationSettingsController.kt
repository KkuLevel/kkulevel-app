package com.kkulevel.notify.controller

import com.kkulevel.common.auth.LoginUser
import com.kkulevel.common.error.ErrorResponse
import com.kkulevel.notify.dto.NotificationSettingsResponse
import com.kkulevel.notify.dto.UpdateNotificationSettingsRequest
import com.kkulevel.notify.service.NotificationSettingService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/**
 * 푸시 종류별 수신 설정 (12 설정).
 * 경로는 `/users/me` 아래지만 `notification_settings`는 notify 테이블이라 auth의 `UserController`가 아니라 여기에 둬요.
 */
@RestController
@RequestMapping("/users/me/notification-settings")
class NotificationSettingsController(
    private val notificationSettingService: NotificationSettingService,
) {
    @Operation(
        summary = "내 푸시 수신 설정",
        description = "한 번도 바꾸지 않았으면 모두 true예요.",
    )
    @GetMapping
    fun get(
        @LoginUser userId: Long,
    ): NotificationSettingsResponse = notificationSettingService.get(userId)

    @Operation(
        summary = "내 푸시 수신 설정 바꾸기",
        description =
            "보낸 키만 바꾸고 바뀐 뒤의 전체 값을 돌려줘요. 끈 종류는 푸시만 오지 않고 알림 목록(11)에는 계속 남아요. " +
                "아무 키도 보내지 않으면 지금 값을 그대로 돌려줘요.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "바뀐 뒤의 전체 값"),
        ApiResponse(
            responseCode = "400",
            description = "`INVALID_REQUEST`: 값이 true/false가 아니거나 JSON 형식이 틀림",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
    )
    @PatchMapping
    fun update(
        @LoginUser userId: Long,
        @RequestBody request: UpdateNotificationSettingsRequest,
    ): NotificationSettingsResponse = notificationSettingService.update(userId, request)
}
