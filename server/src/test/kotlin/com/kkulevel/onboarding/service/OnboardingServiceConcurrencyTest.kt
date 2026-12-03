package com.kkulevel.onboarding.service

import com.kkulevel.onboarding.dto.RatingItem
import com.kkulevel.onboarding.dto.SubmitRatingsResponse
import com.kkulevel.support.IntegrationTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** 02-9로 넘어가는 [완료] 버튼을 빠르게 두 번 누르는 경우예요 (#110 리뷰). */
@IntegrationTest
class OnboardingServiceConcurrencyTest(
    @Autowired private val onboardingService: OnboardingService,
    @Autowired private val jdbcTemplate: JdbcTemplate,
) {
    @Test
    fun `같은 사용자가 평가 저장을 동시에 보내도 모두 성공하고 점수는 한 벌만 남는다`() {
        val userId = newUser()
        // 기준 레벨 그대로 매겨요. 학습이 되는 점수라 422가 나지 않아요
        val ratings =
            jdbcTemplate
                .queryForList("SELECT id, level FROM reference_outfits")
                .map { RatingItem(outfitId = (it["id"] as Number).toLong(), score = it["level"] as Int) }
        val start = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(REQUESTS)
        try {
            val futures =
                (1..REQUESTS).map {
                    pool.submit<SubmitRatingsResponse> {
                        start.await()
                        onboardingService.submit(userId, ratings)
                    }
                }
            start.countDown()
            val results = futures.map { it.get(30, TimeUnit.SECONDS) }

            assertThat(results.map { it.meanOffset }.distinct()).containsExactly(0.0)
            val stored =
                jdbcTemplate.queryForObject(
                    "SELECT count(*) FROM onboarding_ratings WHERE user_id = ?",
                    Int::class.java,
                    userId,
                )
            assertThat(stored).isEqualTo(ratings.size)
        } finally {
            pool.shutdownNow()
        }
    }

    private fun newUser(): Long =
        checkNotNull(
            jdbcTemplate.queryForObject(
                "INSERT INTO users (login_type, provider_sub, created_at) VALUES ('kakao', ?, now()) RETURNING id",
                Long::class.java,
                "onboarding-${UUID.randomUUID()}",
            ),
        )

    companion object {
        private const val REQUESTS = 4
    }
}
