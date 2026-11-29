package com.kkulevel.feedback.service

import com.kkulevel.appointment.service.AppointmentService
import com.kkulevel.notify.domain.NotificationType
import com.kkulevel.notify.dto.NotificationContent
import com.kkulevel.notify.service.NotifyService
import org.slf4j.LoggerFactory
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import java.time.Clock
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/** 약속 다음 날 10시(KST)부터 피드백을 요청해요. 서버 중단에 대비해 최근 3일을 확인해요 (#65). */
@Service
@ConditionalOnProperty(prefix = "kkulevel.feedback.scheduler", name = ["enabled"], havingValue = "true", matchIfMissing = true)
class FeedbackRequestScheduler(
    private val appointmentService: AppointmentService,
    private val notifyService: NotifyService,
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @Scheduled(fixedDelay = 10, timeUnit = TimeUnit.MINUTES)
    fun sendRequests() {
        val now = ZonedDateTime.now(clock.withZone(SEOUL))
        val date = if (now.toLocalTime() < REQUEST_TIME) now.toLocalDate().minusDays(1) else now.toLocalDate()
        val startedBefore = date.atStartOfDay(SEOUL).toOffsetDateTime()
        val targets = appointmentService.findFeedbackTargets(startedBefore.minusDays(3), startedBefore)
        if (targets.isEmpty()) return

        val sent = notifyService.findSentAppointmentIds(targets.map { it.appointmentId }, NotificationType.FEEDBACK_REQUEST)
        for (target in targets) {
            if (target.appointmentId in sent) continue
            try {
                // 전체 실행을 한 트랜잭션으로 묶지 않아요. send가 약속 하나마다 기록을 커밋한 뒤 푸시를 보내요.
                notifyService.send(target.userIds, target.appointmentId, NotificationContent.FeedbackRequest(target.title))
            } catch (e: Exception) {
                log.error("Feedback request failed: appointmentId={}", target.appointmentId, e)
            }
        }
    }

    companion object {
        private val SEOUL = ZoneId.of("Asia/Seoul")
        private val REQUEST_TIME = LocalTime.of(10, 0)
    }
}
