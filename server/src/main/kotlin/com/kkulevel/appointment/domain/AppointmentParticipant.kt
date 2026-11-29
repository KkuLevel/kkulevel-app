package com.kkulevel.appointment.domain

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.OffsetDateTime

/**
 * 약속 하나에 사용자 한 명의 참여 기록이에요. 거절한 사람도 `declined`로 남아요.
 * [selectedLevel]은 본인에게만 보여 줘요. 다른 참여자에게 나가는 응답에는 [isSubmitted]만 써요 (A-8).
 */
@Entity
@Table(name = "appointment_participants")
class AppointmentParticipant(
    @Column(nullable = false)
    val appointmentId: Long,
    @Column(nullable = false)
    val userId: Long,
    @Column(nullable = false)
    var status: ParticipantStatus,
    var selectedLevel: Int? = null,
    var submittedAt: OffsetDateTime? = null,
    var resultLevel: Int? = null,
    @Column(nullable = false)
    var joinedAt: OffsetDateTime,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0

    fun isJoined(): Boolean = status == ParticipantStatus.JOINED

    fun isSubmitted(): Boolean = selectedLevel != null

    /** 거절했던 사람이 다시 참여해요. 레벨은 새로 입력해요 */
    fun join(now: OffsetDateTime) {
        status = ParticipantStatus.JOINED
        joinedAt = now
    }

    /** 처음 제출과 수정 모두 이 메서드예요. 결과가 나온 뒤에는 Service가 막아요 (A-7) */
    fun submit(
        level: Int,
        now: OffsetDateTime,
    ) {
        selectedLevel = level
        submittedAt = now
    }

    /** 공통 레벨을 내 스케일로 되돌린 결과 레벨이에요 (C-5). 본인에게만 보여 줘요 (A-9) */
    fun applyResultLevel(level: Int) {
        resultLevel = level
    }

    companion object {
        fun joined(
            appointmentId: Long,
            userId: Long,
            now: OffsetDateTime,
        ) = AppointmentParticipant(
            appointmentId = appointmentId,
            userId = userId,
            status = ParticipantStatus.JOINED,
            joinedAt = now,
        )

        fun declined(
            appointmentId: Long,
            userId: Long,
            now: OffsetDateTime,
        ) = AppointmentParticipant(
            appointmentId = appointmentId,
            userId = userId,
            status = ParticipantStatus.DECLINED,
            joinedAt = now,
        )
    }
}
