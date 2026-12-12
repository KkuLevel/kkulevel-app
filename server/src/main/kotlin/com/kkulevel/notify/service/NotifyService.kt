package com.kkulevel.notify.service

import com.kkulevel.notify.domain.Notification
import com.kkulevel.notify.domain.NotificationRepository
import com.kkulevel.notify.domain.NotificationType
import com.kkulevel.notify.dto.NotificationContent
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.TransactionDefinition
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager
import org.springframework.transaction.support.TransactionTemplate
import java.time.Duration
import java.time.OffsetDateTime

/**
 * 다른 기능이 알림을 보낼 때 부르는 곳이에요 (docs/internal-api.md §3).
 *
 * 순서 (#16 결론):
 * 1. 호출한 쪽의 트랜잭션 안에서 `notifications`를 저장해요. 호출한 쪽이 롤백되면 기록도 같이 롤백돼요.
 * 2. 커밋된 뒤에 FCM으로 보내요. 커밋이 실패하면 푸시도 나가지 않아요.
 *    트랜잭션 없이 부르면(스케줄러 등) [send]가 연 트랜잭션이 끝나자마자 보내요.
 * 3. FCM이 무효라고 알려 준 토큰은 새 트랜잭션에서 지워요.
 *
 * 친구 요청 알림은 같은 사람이 같은 사람에게 24시간 안에 이미 남겼으면 기록도 푸시도 만들지 않아요.
 * 요청 → 취소 → 요청을 되풀이해 알림을 계속 보내지 못하게 하려는 거예요 (정책서 N-14).
 *
 * 그 종류의 푸시를 끈 사용자(12 설정)도 기록은 남겨요. 푸시만 보내지 않아서 11 목록에는 보여요.
 * 피드백 요청 스케줄러가 기록으로 중복을 거르므로([findSentAppointmentIds]) 기록을 빼면 안 돼요.
 *
 * FCM 발송 실패는 로그로만 남기고 예외를 던지지 않아요. 호출한 쪽의 결과에 영향을 주지 않아요.
 * 단, 1번 저장이 실패하면(DB 오류) 호출한 쪽 트랜잭션과 같이 실패해요.
 *
 * 트랜잭션은 애너테이션 대신 [TransactionTemplate]으로 열어요. 같은 동작을 프록시 없이 테스트하기 위해서예요.
 */
@Service
class NotifyService(
    private val notificationRepository: NotificationRepository,
    private val deviceTokenService: DeviceTokenService,
    private val notificationSettingService: NotificationSettingService,
    private val pushSender: PushSender,
    transactionManager: PlatformTransactionManager,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    /** 호출한 쪽 트랜잭션이 있으면 거기에 참여하고, 없으면 새로 열어요 */
    private val joinOrStart = TransactionTemplate(transactionManager)

    /** 커밋 뒤에는 원래 트랜잭션에 쓸 수 없어서 새로 열어요 */
    private val startNew =
        TransactionTemplate(transactionManager).apply {
            propagationBehavior = TransactionDefinition.PROPAGATION_REQUIRES_NEW
        }

    /** 조회만 하는 메서드용. 호출한 쪽 트랜잭션이 있으면 거기에 참여해요 */
    private val readOnly =
        TransactionTemplate(transactionManager).apply {
            isReadOnly = true
        }

    /**
     * [appointmentIds] 중 [type] 알림을 이미 보낸 약속 id를 돌려줘요 (#63).
     * 피드백 요청 스케줄러가 같은 약속에 두 번 보내지 않게 거를 때 써요.
     *
     * 약속 단위로만 봐요. 누구에게 보냈는지는 보지 않아서, 참여자 한 명에게만 기록이 있어도 보낸 약속으로 쳐요.
     * [appointmentIds]가 비어 있으면 쿼리 없이 빈 Set을 돌려줘요.
     */
    fun findSentAppointmentIds(
        appointmentIds: Collection<Long>,
        type: NotificationType,
    ): Set<Long> {
        if (appointmentIds.isEmpty()) return emptySet()

        return readOnly
            .execute { notificationRepository.findSentAppointmentIds(appointmentIds.distinct(), type) }
            .orEmpty()
            .toSet()
    }

    /**
     * [userIds] 각각에게 [content] 알림을 기록하고, 커밋 뒤에 그 사용자들의 기기로 푸시를 보내요.
     * 이 종류의 푸시를 끈 사용자는 기록만 하고 푸시를 보내지 않아요.
     * [appointmentId]는 약속 알림이면 그 약속 id, 친구 요청처럼 약속과 상관없는 알림이면 null이에요.
     */
    fun send(
        userIds: Collection<Long>,
        appointmentId: Long?,
        content: NotificationContent,
    ) {
        require((appointmentId == null) == (content.type == NotificationType.FRIEND_REQUEST)) {
            "appointmentId must be null only for ${NotificationType.FRIEND_REQUEST.value}, but was $appointmentId for ${content.type.value}"
        }
        val candidates = userIds.distinct()
        if (candidates.isEmpty()) return

        joinOrStart.executeWithoutResult {
            val now = OffsetDateTime.now()
            val recipients = candidates - recentlyNotified(candidates, content, now)
            if (recipients.isEmpty()) {
                log.info("Notification {} skipped: already sent within {}", content.type.value, REPEAT_WINDOW)
                return@executeWithoutResult
            }
            notificationRepository.saveAll(
                recipients.map {
                    Notification(
                        userId = it,
                        type = content.type,
                        appointmentId = appointmentId,
                        actorUserId = content.actorUserId,
                        title = content.title,
                        body = content.body,
                        createdAt = now,
                    )
                },
            )
            val pushRecipients = recipients - notificationSettingService.findMutedUserIds(recipients, content.type)
            if (pushRecipients.isEmpty()) {
                log.info("Push {} skipped: all {} recipients turned it off", content.type.value, recipients.size)
                return@executeWithoutResult
            }
            // 토큰은 커밋 전에 읽어 둬요. 커밋 뒤 콜백에서는 원래 트랜잭션으로 조회할 수 없어요
            val tokens = deviceTokenService.findTokens(pushRecipients)
            val message = PushMessage(title = content.title, body = content.body, data = data(appointmentId, content))
            TransactionSynchronizationManager.registerSynchronization(
                object : TransactionSynchronization {
                    override fun afterCommit() = push(tokens, message, content, pushRecipients.size)
                },
            )
        }
    }

    /** 같은 사람이 [REPEAT_WINDOW] 안에 이미 같은 종류 알림을 남긴 받는 사람. 일으킨 사람이 없는 약속 알림은 거르지 않아요 */
    private fun recentlyNotified(
        candidates: List<Long>,
        content: NotificationContent,
        now: OffsetDateTime,
    ): Set<Long> {
        val actorUserId = content.actorUserId ?: return emptySet()
        return notificationRepository
            .findRecipientIdsNotifiedSince(actorUserId, content.type, candidates, now.minus(REPEAT_WINDOW))
            .toSet()
    }

    private fun push(
        tokens: List<String>,
        message: PushMessage,
        content: NotificationContent,
        recipientCount: Int,
    ) {
        try {
            val result = pushSender.send(tokens, message)
            log.info(
                "Push {}: recipients={}, tokens={}, sent={}, invalid={}",
                content.type.value,
                recipientCount,
                tokens.size,
                result.sent,
                result.invalidTokens.size,
            )
            if (result.invalidTokens.isNotEmpty()) {
                startNew.executeWithoutResult { deviceTokenService.removeInvalid(result.invalidTokens) }
            }
        } catch (e: Exception) {
            // 이미 커밋된 뒤라 호출한 쪽에 알릴 방법이 없어요. 기록은 남아 있어요
            log.error("Push {} failed after commit", content.type.value, e)
        }
    }

    /** 앱이 탭했을 때 이동할 화면 정보 (#19). FCM data 값은 문자열만 돼서 약속이 없으면 `appointment_id`를 빼요 */
    private fun data(
        appointmentId: Long?,
        content: NotificationContent,
    ): Map<String, String> =
        buildMap {
            put("type", content.type.value)
            appointmentId?.let { put("appointment_id", it.toString()) }
            put("screen", content.type.screen)
        }

    companion object {
        /** 같은 사람이 같은 사람에게 친구 요청 알림을 다시 남기지 않는 기간 */
        val REPEAT_WINDOW: Duration = Duration.ofHours(24)
    }
}
