package com.kkulevel.notify.service

import com.kkulevel.common.event.UserWithdrawnEvent
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component

/**
 * 탈퇴한 사람의 기기 토큰과 알림 설정을 탈퇴 트랜잭션 안에서 지워요 (internal-api §9).
 * 이벤트를 받기만 하고 auth를 호출하지 않아요. 받은 알림 기록(`notifications`)은 그대로 둬요.
 */
@Component
class NotifyWithdrawalListener(
    private val deviceTokenService: DeviceTokenService,
    private val notificationSettingService: NotificationSettingService,
) {
    @EventListener
    fun onUserWithdrawn(event: UserWithdrawnEvent) {
        deviceTokenService.deleteAllOf(event.userId)
        notificationSettingService.deleteOf(event.userId)
    }
}
