package com.kkulevel.onboarding.domain

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query

interface ReferenceOutfitRepository : JpaRepository<ReferenceOutfit, Long> {
    fun findAllByOrderByDisplayOrderAsc(): List<ReferenceOutfit>
}

interface LevelLabelRepository : JpaRepository<LevelLabel, Int> {
    fun findAllByOrderByLevelAsc(): List<LevelLabel>
}

interface OnboardingRatingRepository : JpaRepository<OnboardingRating, Long> {
    fun findAllByUserId(userId: Long): List<OnboardingRating>

    /** 다시 매기기 전에 내 점수를 모두 지워요. 같은 트랜잭션에서 새 점수를 넣어요. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM OnboardingRating r WHERE r.userId = :userId")
    fun deleteAllByUserId(userId: Long): Int
}
