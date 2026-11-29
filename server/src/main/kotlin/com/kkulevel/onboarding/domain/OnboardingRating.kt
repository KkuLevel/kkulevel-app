package com.kkulevel.onboarding.domain

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.OffsetDateTime

/** 기준 착장 하나에 매긴 내 점수 (1~5). */
@Entity
@Table(name = "onboarding_ratings")
class OnboardingRating(
    @Column(nullable = false)
    val userId: Long,
    @Column(nullable = false)
    val outfitId: Long,
    @Column(nullable = false)
    val score: Int,
    @Column(nullable = false)
    val ratedAt: OffsetDateTime,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0
}
