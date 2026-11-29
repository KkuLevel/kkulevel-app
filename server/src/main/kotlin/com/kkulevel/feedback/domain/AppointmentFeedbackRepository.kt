package com.kkulevel.feedback.domain

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query

interface AppointmentFeedbackRepository : JpaRepository<AppointmentFeedback, Long> {
    fun existsByAppointmentIdAndUserId(
        appointmentId: Long,
        userId: Long,
    ): Boolean

    /** [appointmentIds] 중 [userId]가 이미 피드백을 남긴 약속 id */
    @Query(
        "SELECT f.appointmentId FROM AppointmentFeedback f " +
            "WHERE f.userId = :userId AND f.appointmentId IN :appointmentIds",
    )
    fun findAppointmentIdsByUserIdAndAppointmentIdIn(
        userId: Long,
        appointmentIds: Collection<Long>,
    ): List<Long>
}
