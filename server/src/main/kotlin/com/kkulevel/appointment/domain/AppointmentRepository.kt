package com.kkulevel.appointment.domain

import org.springframework.data.jpa.repository.JpaRepository
import java.time.OffsetDateTime

interface AppointmentRepository : JpaRepository<Appointment, Long> {
    fun findByInviteCode(inviteCode: String): Appointment?

    fun existsByInviteCode(inviteCode: String): Boolean

    fun findAllByIdInAndStatusNotOrderByStartsAtAscIdAsc(
        ids: Collection<Long>,
        status: AppointmentStatus,
    ): List<Appointment>

    /** [ids] 중 [statuses]이고 시작 시각이 [startsAt]보다 이른 약속을 최근 순으로 */
    fun findAllByIdInAndStatusInAndStartsAtBeforeOrderByStartsAtDescIdDesc(
        ids: Collection<Long>,
        statuses: Collection<AppointmentStatus>,
        startsAt: OffsetDateTime,
    ): List<Appointment>

    /** [statuses]이고 시작 시각이 [startsAtFrom] 이후(같은 시각 포함), [startsAtTo]보다 이른 약속을 오래된 순으로 */
    fun findAllByStatusInAndStartsAtGreaterThanEqualAndStartsAtBeforeOrderByStartsAtAscIdAsc(
        statuses: Collection<AppointmentStatus>,
        startsAtFrom: OffsetDateTime,
        startsAtTo: OffsetDateTime,
    ): List<Appointment>
}
