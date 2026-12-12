package com.kkulevel.feedback.domain

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.OffsetDateTime

/** 약속 하나에 사용자 한 명이 남긴 피드백이에요. 고치거나 지우지 않아요. 저장은 `FeedbackService.submit`으로만 해요. */
@Entity
@Table(name = "appointment_feedbacks")
class AppointmentFeedback(
    @Column(nullable = false)
    val appointmentId: Long,
    @Column(nullable = false)
    val userId: Long,
    @Column(nullable = false)
    val answer: FeedbackAnswer,
    @Column(nullable = false)
    val createdAt: OffsetDateTime,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0
}
