package com.kkulevel.notify.service

import com.kkulevel.common.event.UserWithdrawnEvent
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component

/**
 * 탈퇴한 사람의 기기 토큰, 알림 설정, 그 사람이 보낸 친구 요청 알림을 탈퇴 트랜잭션 안에서 지워요 (internal-api §9).
 * 친구 요청은 friend가 지우므로 알림만 남으면 없는 요청을 가리켜요. 그 사람이 받은 알림 기록은 그대로 둬요.
 * 이벤트를 받기만 하고 auth를 호출하지 않아요.
 */
@Component
class NotifyWithdrawalListener(
    private val deviceTokenService: DeviceTokenService,
    private val notificationSettingService: NotificationSettingService,
    private val notificationService: NotificationService,
) {
    @EventListener
    fun onUserWithdrawn(event: UserWithdrawnEvent) {
        deviceTokenService.deleteAllOf(event.userId)
        notificationSettingService.deleteOf(event.userId)
        notificationService.deleteSentBy(event.userId)
    }
}
