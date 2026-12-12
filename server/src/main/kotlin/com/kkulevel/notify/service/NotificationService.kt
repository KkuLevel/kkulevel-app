package com.kkulevel.notify.service

import com.kkulevel.common.error.ApiException
import com.kkulevel.common.error.ErrorCode
import com.kkulevel.notify.domain.NotificationRepository
import com.kkulevel.notify.dto.NotificationResponse
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.OffsetDateTime

/** 내 알림 목록과 읽음 처리 (11 알림). 저장은 [NotifyService.send]가 해요. */
@Service
@Transactional(readOnly = true)
class NotificationService(
    private val notificationRepository: NotificationRepository,
) {
    /** 최신 100개만 돌려줘요. 앱에 더 보기가 없어서 페이지는 나누지 않아요. */
    fun list(userId: Long): List<NotificationResponse> =
        notificationRepository.findTop100ByUserIdOrderByCreatedAtDescIdDesc(userId).map(NotificationResponse::from)

    /** 남의 알림이거나 없는 알림이면 404예요. 남의 알림이 있는지 알려 주지 않으려고 403 대신 404를 써요. */
    @Transactional
    fun markRead(
        userId: Long,
        id: Long,
    ) {
        val notification =
            notificationRepository.findByIdOrNull(id)?.takeIf { it.userId == userId }
                ?: throw ApiException(ErrorCode.NOTIFICATION_NOT_FOUND, "notification $id not found")
        notification.markRead(OffsetDateTime.now())
    }

    /** 목록에 보이지 않는 오래된 알림까지 모두 읽음으로 바꿔요. */
    @Transactional
    fun markAllRead(userId: Long) {
        notificationRepository.markAllRead(userId, OffsetDateTime.now())
    }

    /** 탈퇴한 사용자가 보낸 친구 요청 알림을 받는 사람의 목록에서 지워요. 탈퇴 트랜잭션 안에서 불러요 (internal-api §9). */
    @Transactional
    fun deleteSentBy(userId: Long) {
        notificationRepository.deleteAllByActorUserId(userId)
    }
}
