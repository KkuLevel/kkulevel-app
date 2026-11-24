package com.kkulevel.notify.controller

import com.kkulevel.common.auth.LoginUser
import com.kkulevel.notify.dto.RegisterDeviceRequest
import com.kkulevel.notify.dto.UnregisterDeviceRequest
import com.kkulevel.notify.service.DeviceTokenService
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

/**
 * 푸시 기기 토큰 (04-C 알림 권한 이후, 로그아웃).
 * 토큰은 URL에 넣지 않고 본문으로 받아요. 길고 `:`가 들어 있고, URL은 접근 로그에 남아요.
 */
@RestController
@RequestMapping("/devices")
class DeviceController(
    private val deviceTokenService: DeviceTokenService,
) {
    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun register(
        @LoginUser userId: Long,
        @Valid @RequestBody request: RegisterDeviceRequest,
    ) = deviceTokenService.register(userId, request.token, request.platform)

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun unregister(
        @LoginUser userId: Long,
        @Valid @RequestBody request: UnregisterDeviceRequest,
    ) = deviceTokenService.unregister(userId, request.token)
}
