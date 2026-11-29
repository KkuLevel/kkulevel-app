package com.kkulevel.notify.domain

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query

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
}
