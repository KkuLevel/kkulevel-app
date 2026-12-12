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

    /** [userIds] 중 [actorUserId]가 [since] 뒤에 [type] 알림을 이미 남긴 받는 사람 id. 친구 요청 알림을 되풀이하지 않게 걸러요 */
    @Query(
        "SELECT DISTINCT n.userId FROM Notification n " +
            "WHERE n.actorUserId = :actorUserId AND n.type = :type AND n.userId IN :userIds AND n.createdAt > :since",
    )
    fun findRecipientIdsNotifiedSince(
        actorUserId: Long,
        type: NotificationType,
        userIds: Collection<Long>,
        since: OffsetDateTime,
    ): List<Long>

    /** [actorUserId]가 일으킨 알림(친구 요청)을 모두 지워요. 받는 사람이 누구든 지워요 */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM Notification n WHERE n.actorUserId = :actorUserId")
    fun deleteAllByActorUserId(actorUserId: Long): Int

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
