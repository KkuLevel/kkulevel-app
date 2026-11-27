package com.kkulevel.notify.dto

import com.kkulevel.notify.domain.DevicePlatform
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

/** `POST /devices`. 앱이 FCM 토큰을 받거나 토큰이 바뀔 때(`onTokenRefresh`)마다 보내요. */
data class RegisterDeviceRequest(
    @field:NotBlank @field:Size(max = MAX_TOKEN_LENGTH)
    val token: String,
    val platform: DevicePlatform,
)

/** `DELETE /devices`. 로그아웃할 때 토큰을 지우기 전에 보내요. */
data class UnregisterDeviceRequest(
    @field:NotBlank @field:Size(max = MAX_TOKEN_LENGTH)
    val token: String,
)

/** device_tokens.token 컬럼 길이와 같아요 */
const val MAX_TOKEN_LENGTH = 4096
