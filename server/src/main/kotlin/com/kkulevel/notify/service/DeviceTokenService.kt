package com.kkulevel.notify.service

import com.kkulevel.notify.domain.DevicePlatform
import com.kkulevel.notify.domain.DeviceTokenRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.OffsetDateTime

@Service
@Transactional(readOnly = true)
class DeviceTokenService(
    private val deviceTokenRepository: DeviceTokenRepository,
) {
    /** 같은 토큰이 다른 사용자에게 있으면(같은 기기에서 계정 전환) 지금 사용자로 옮겨요. 에러를 내지 않아요. */
    @Transactional
    fun register(
        userId: Long,
        token: String,
        platform: DevicePlatform,
    ) {
        deviceTokenRepository.upsert(userId, token, platform.value, OffsetDateTime.now())
    }

    /** 내 토큰이 아니거나 이미 지워졌어도 성공으로 봐요 (여러 번 불러도 같은 결과). */
    @Transactional
    fun unregister(
        userId: Long,
        token: String,
    ) {
        deviceTokenRepository.deleteByTokenAndUserId(token, userId)
    }

    /** 알림 발송용: 사용자들의 토큰 전체 */
    fun findTokens(userIds: Collection<Long>): List<String> =
        if (userIds.isEmpty()) emptyList() else deviceTokenRepository.findAllByUserIdIn(userIds).map { it.token }

    /** 탈퇴한 사용자의 토큰을 모두 지워요. 탈퇴 트랜잭션 안에서 불러요 (internal-api §9). */
    @Transactional
    fun deleteAllOf(userId: Long) {
        deviceTokenRepository.deleteAllByUserId(userId)
    }

    /** FCM이 무효라고 알려 준 토큰([PushResult.invalidTokens])을 지워요. */
    @Transactional
    fun removeInvalid(tokens: Collection<String>) {
        if (tokens.isNotEmpty()) deviceTokenRepository.deleteAllByTokenIn(tokens)
    }
}
