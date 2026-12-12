package com.kkulevel.notify.domain

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import java.time.OffsetDateTime

interface NotificationRepository : JpaRepository<Notification, Long> {
    /** [appointmentIds] 중 [type] 알림 기록이 한 줄이라도 있는 약속 id. 받는 사람이 여럿이어도 한 번만 나와요. */
    @Query(
        "SELECT DISTINCT n.appointmentId FROM Notification n " +
            "WHERE n.appointmentId IN :appointmentIds AND n.type = :type",
    )
    fun findSentAppointmentIds(
        appointmentIds: Collection<Long>,
        type: NotificationType,
    ): List<Long>

    /** 내 알림 최신 100개 (11 목록). 같은 시각에 저장한 줄은 나중에 넣은 것이 먼저예요 */
    fun findTop100ByUserIdOrderByCreatedAtDescIdDesc(userId: Long): List<Notification>

    /** 안 읽은 내 알림을 모두 읽음으로 바꿔요. 이미 읽은 알림의 시각은 그대로 둬요. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE Notification n SET n.readAt = :now WHERE n.userId = :userId AND n.readAt IS NULL")
    fun markAllRead(
        userId: Long,
        now: OffsetDateTime,
    ): Int
}
