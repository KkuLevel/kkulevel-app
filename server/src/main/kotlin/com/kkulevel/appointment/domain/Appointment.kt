package com.kkulevel.appointment.domain

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.OffsetDateTime

@Entity
@Table(name = "appointments")
class Appointment(
    @Column(nullable = false)
    val creatorId: Long,
    @Column(nullable = false)
    var title: String,
    @Column(nullable = false)
    var startsAt: OffsetDateTime,
    var place: String?,
    @Column(nullable = false)
    val inviteCode: String,
    @Column(nullable = false)
    var status: AppointmentStatus = AppointmentStatus.COLLECTING,
    var commonScore: Double? = null,
    var resultedAt: OffsetDateTime? = null,
    @Column(nullable = false)
    val createdAt: OffsetDateTime,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0

    fun isCreatedBy(userId: Long): Boolean = creatorId == userId

    fun isCollecting(): Boolean = status == AppointmentStatus.COLLECTING

    fun isCancelled(): Boolean = status == AppointmentStatus.CANCELLED

    /** 결과가 나온 약속이에요. `done`도 결과가 있어요 */
    fun isResulted(): Boolean = status == AppointmentStatus.RESULTED || status == AppointmentStatus.DONE

    /** 계산한 공통 레벨을 저장하고 결과가 나온 상태로 바꿔요 (C-4, C-7) */
    fun markResulted(
        commonScore: Double,
        now: OffsetDateTime,
    ) {
        status = AppointmentStatus.RESULTED
        this.commonScore = commonScore
        resultedAt = now
    }

    fun update(
        title: String,
        startsAt: OffsetDateTime,
        place: String?,
    ) {
        this.title = title
        this.startsAt = startsAt
        this.place = place
    }

    fun cancel() {
        status = AppointmentStatus.CANCELLED
    }
}
