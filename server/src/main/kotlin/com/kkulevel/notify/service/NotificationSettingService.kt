package com.kkulevel.notify.service

import com.kkulevel.notify.domain.NotificationSettingRepository
import com.kkulevel.notify.domain.NotificationType
import com.kkulevel.notify.dto.NotificationSettingsResponse
import com.kkulevel.notify.dto.UpdateNotificationSettingsRequest
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.OffsetDateTime

/** 푸시 종류별 수신 설정 (12 설정). 줄이 없으면 모두 켠 것으로 봐요. */
@Service
@Transactional(readOnly = true)
class NotificationSettingService(
    private val notificationSettingRepository: NotificationSettingRepository,
) {
    fun get(userId: Long): NotificationSettingsResponse =
        notificationSettingRepository.findByIdOrNull(userId)?.let(NotificationSettingsResponse::from)
            ?: NotificationSettingsResponse.DEFAULT

    /** 보낸 키만 바꾸고 바뀐 뒤의 전체 값을 돌려줘요. 아무 키도 없으면 줄을 만들지 않고 지금 값을 돌려줘요. */
    @Transactional
    fun update(
        userId: Long,
        request: UpdateNotificationSettingsRequest,
    ): NotificationSettingsResponse {
        if (listOf(request.submitted, request.result, request.feedbackRequest, request.friendRequest).all { it == null }) {
            return get(userId)
        }

        val now = OffsetDateTime.now()
        notificationSettingRepository.insertDefaultIfAbsent(userId, now)
        val setting =
            notificationSettingRepository.findForUpdate(userId)
                ?: throw IllegalStateException("notification setting of user $userId is missing after insert")
        setting.update(request.submitted, request.result, request.feedbackRequest, request.friendRequest, now)
        return NotificationSettingsResponse.from(setting)
    }

    /** 탈퇴한 사용자의 설정 줄을 지워요. 줄이 없어도 그대로 성공이에요 (internal-api §9). */
    @Transactional
    fun deleteOf(userId: Long) {
        notificationSettingRepository.deleteByUserId(userId)
    }

    /** 발송용: [userIds] 중 [type] 푸시를 끈 사용자. 비어 있으면 쿼리 없이 빈 Set이에요. */
    fun findMutedUserIds(
        userIds: Collection<Long>,
        type: NotificationType,
    ): Set<Long> =
        if (userIds.isEmpty()) {
            emptySet()
        } else {
            notificationSettingRepository
                .findAllByUserIdIn(userIds)
                .filterNot { it.isEnabled(type) }
                .mapTo(mutableSetOf()) { it.userId }
        }
}
