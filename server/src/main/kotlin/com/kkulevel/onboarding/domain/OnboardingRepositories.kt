package com.kkulevel.onboarding.domain

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface ReferenceOutfitRepository : JpaRepository<ReferenceOutfit, Long> {
    fun findAllByOrderByDisplayOrderAsc(): List<ReferenceOutfit>
}

interface LevelLabelRepository : JpaRepository<LevelLabel, Int> {
    fun findAllByOrderByLevelAsc(): List<LevelLabel>
}

interface OnboardingRatingRepository : JpaRepository<OnboardingRating, Long> {
    fun findAllByUserId(userId: Long): List<OnboardingRating>

    /**
     * 이 사용자의 평가 저장을 한 번에 하나씩 하도록 잠가요. 트랜잭션이 끝나면 저절로 풀려요 (PostgreSQL advisory lock).
     * 같은 사용자가 동시에 두 번 보내면, 뒤 요청이 앞 요청의 커밋을 기다렸다가 지우고 다시 넣어서 UQ 위반(500)이 나지 않아요.
     * 키는 (기능 구분, 사용자 id)예요. 다른 기능이 advisory lock을 쓰면 첫 번째 키를 다르게 써요.
     */
    @Query(value = "SELECT 1 FROM pg_advisory_xact_lock(:lockClass, :userId)", nativeQuery = true)
    fun lockRatingsOf(
        @Param("lockClass") lockClass: Int,
        @Param("userId") userId: Int,
    ): Int

    /** 다시 매기기 전에 내 점수를 모두 지워요. 같은 트랜잭션에서 새 점수를 넣어요. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM OnboardingRating r WHERE r.userId = :userId")
    fun deleteAllByUserId(userId: Long): Int
}
