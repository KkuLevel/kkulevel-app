package com.kkulevel.appointment.domain

import org.springframework.data.jpa.repository.JpaRepository

interface AppointmentRepository : JpaRepository<Appointment, Long> {
    fun findByInviteCode(inviteCode: String): Appointment?

    fun existsByInviteCode(inviteCode: String): Boolean

    fun findAllByIdInAndStatusNotOrderByStartsAtAscIdAsc(
        ids: Collection<Long>,
        status: AppointmentStatus,
    ): List<Appointment>
}
