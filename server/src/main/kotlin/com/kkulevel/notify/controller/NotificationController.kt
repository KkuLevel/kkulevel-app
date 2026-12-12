package com.kkulevel.notify.controller

import com.kkulevel.common.auth.LoginUser
import com.kkulevel.common.dto.ItemsResponse
import com.kkulevel.common.error.ErrorResponse
import com.kkulevel.notify.dto.NotificationResponse
import com.kkulevel.notify.service.NotificationService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

/** 받은 알림 목록과 읽음 처리 (11 알림). 모두 내 알림만 다뤄요. */
@RestController
@RequestMapping("/notifications")
class NotificationController(
    private val notificationService: NotificationService,
) {
    @Operation(
        summary = "내 알림 목록",
        description =
            "내가 받은 알림을 최신순으로 최근 100개까지 돌려줘요. 푸시를 끈 종류의 알림도 들어 있어요. " +
                "type과 appointment_id는 푸시 data와 같아서, 눌렀을 때 푸시를 눌렀을 때와 같은 화면으로 가면 돼요. " +
                "friend_request는 약속이 없어서 appointment_id가 null이고, 09 친구 탭으로 가요.",
    )
    @GetMapping
    fun list(
        @LoginUser userId: Long,
    ): ItemsResponse<NotificationResponse> = ItemsResponse(notificationService.list(userId))

    @Operation(
        summary = "알림 하나 읽음",
        description = "이미 읽은 알림이면 처음 읽은 시각을 그대로 두고 204를 돌려줘요.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "204", description = "읽음으로 바꿈"),
        ApiResponse(
            responseCode = "404",
            description = "`NOTIFICATION_NOT_FOUND`: 없는 알림이거나 남의 알림",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
    )
    @PostMapping("/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun markRead(
        @LoginUser userId: Long,
        @PathVariable id: Long,
    ) = notificationService.markRead(userId, id)

    @Operation(
        summary = "내 알림 모두 읽음",
        description = "안 읽은 내 알림을 모두 읽음으로 바꿔요. 목록에 보이지 않는 오래된 알림도 포함해요. 안 읽은 알림이 없어도 204예요.",
    )
    @PostMapping("/read-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun markAllRead(
        @LoginUser userId: Long,
    ) = notificationService.markAllRead(userId)
}
