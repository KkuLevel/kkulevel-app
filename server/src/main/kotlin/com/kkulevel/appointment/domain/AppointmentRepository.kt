package com.kkulevel.appointment.domain

import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import java.time.OffsetDateTime

interface AppointmentRepository : JpaRepository<Appointment, Long> {
    /**
     * 약속을 읽으면서 행을 잠가요(`FOR UPDATE`). 약속 행을 바꾸는 요청(제출, 입장, 수정, 취소)을 약속마다 하나씩 처리해요.
     * 결과가 한 번만 계산되고, 결과와 동시에 들어온 수정이 결과 상태를 덮어쓰지 않게 해요.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Appointment a WHERE a.id = :id")
    fun findByIdForUpdate(id: Long): Appointment?

    /** 초대 코드로 찾으면서 행을 잠가요. 입장이 결과 계산과 겹치지 않게 해요 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Appointment a WHERE a.inviteCode = :inviteCode")
    fun findByInviteCodeForUpdate(inviteCode: String): Appointment?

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
