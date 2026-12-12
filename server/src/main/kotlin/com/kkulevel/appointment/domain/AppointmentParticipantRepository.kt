package com.kkulevel.appointment.domain

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query

interface AppointmentParticipantRepository : JpaRepository<AppointmentParticipant, Long> {
    fun findByAppointmentIdAndUserId(
        appointmentId: Long,
        userId: Long,
    ): AppointmentParticipant?

    fun findAllByUserIdAndStatus(
        userId: Long,
        status: ParticipantStatus,
    ): List<AppointmentParticipant>

    fun findAllByAppointmentIdAndStatusOrderByJoinedAtAscIdAsc(
        appointmentId: Long,
        status: ParticipantStatus,
    ): List<AppointmentParticipant>

    fun findAllByAppointmentIdInAndStatus(
        appointmentIds: Collection<Long>,
        status: ParticipantStatus,
    ): List<AppointmentParticipant>

    fun countByAppointmentIdAndStatus(
        appointmentId: Long,
        status: ParticipantStatus,
    ): Long

    /** 약속마다 [status]인 참여자 수와 그중 레벨을 제출한 수예요. 참여자가 없는 약속은 결과에 없어요 */
    @Query(
        """
        SELECT new com.kkulevel.appointment.domain.ParticipantCounts(
            p.appointmentId, COUNT(p), COUNT(p.selectedLevel)
        )
        FROM AppointmentParticipant p
        WHERE p.appointmentId IN :appointmentIds AND p.status = :status
        GROUP BY p.appointmentId
        """,
    )
    fun countAllByAppointmentIds(
        appointmentIds: Collection<Long>,
        status: ParticipantStatus,
    ): List<ParticipantCounts>

    /**
     * [userId]와 [otherUserIds]의 각 사람이 함께 [joined] 상태로 참여한 약속 수예요. [excluded] 상태의 약속은 세지 않아요.
     * 함께한 약속이 없는 사람은 결과에 없어요.
     */
    @Query(
        """
        SELECT new com.kkulevel.appointment.domain.SharedAppointmentCount(theirs.userId, COUNT(theirs))
        FROM AppointmentParticipant mine, AppointmentParticipant theirs, Appointment a
        WHERE mine.userId = :userId AND mine.status = :joined
          AND theirs.appointmentId = mine.appointmentId AND theirs.userId IN :otherUserIds AND theirs.status = :joined
          AND a.id = mine.appointmentId AND a.status <> :excluded
        GROUP BY theirs.userId
        """,
    )
    fun countSharedAppointments(
        userId: Long,
        otherUserIds: Collection<Long>,
        joined: ParticipantStatus,
        excluded: AppointmentStatus,
    ): List<SharedAppointmentCount>
}

data class ParticipantCounts(
    val appointmentId: Long,
    val participantCount: Long,
    val submittedCount: Long,
)

data class SharedAppointmentCount(
    val userId: Long,
    val count: Long,
)
