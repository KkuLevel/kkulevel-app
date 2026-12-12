package com.kkulevel.notify.dto

import io.swagger.v3.oas.annotations.media.Schema

/** `PATCH /users/me/notification-settings` (12 설정). 보낸 키만 바뀌어요. */
@Schema(description = "바꿀 푸시 종류만 보내요. 빠지거나 null인 키는 그대로 둬요")
data class UpdateNotificationSettingsRequest(
    @field:Schema(description = "누군가 레벨을 입력했을 때 푸시", example = "false", nullable = true)
    val submitted: Boolean? = null,
    @field:Schema(description = "결과가 나왔을 때 푸시", example = "false", nullable = true)
    val result: Boolean? = null,
    @field:Schema(description = "약속 다음 날 피드백 요청 푸시", example = "true", nullable = true)
    val feedbackRequest: Boolean? = null,
    @field:Schema(description = "누가 나에게 친구 요청을 보냈을 때 푸시", example = "true", nullable = true)
    val friendRequest: Boolean? = null,
)
