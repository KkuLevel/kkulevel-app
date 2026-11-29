package com.kkulevel.feedback.service

import com.kkulevel.common.error.ApiException
import com.kkulevel.common.error.ErrorCode
import com.kkulevel.feedback.FeedbackFixtures
import com.kkulevel.feedback.FeedbackFixtures.Companion.SEOUL
import com.kkulevel.feedback.domain.FeedbackAnswer
import com.kkulevel.support.IntegrationTest
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import java.time.OffsetDateTime
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** 실제 트랜잭션과 실제 `ScaleService`로 "저장과 보정은 함께 성공하거나 함께 실패한다"와 동시 요청을 확인해요. */
@IntegrationTest
class FeedbackServiceTest(
    @Autowired private val feedbackService: FeedbackService,
    @Autowired private val jdbcTemplate: JdbcTemplate,
    @Autowired private val transactionManager: PlatformTransactionManager,
) {
    private val fixtures = FeedbackFixtures(jdbcTemplate)

    @AfterEach
    fun cleanUp() {
        fixtures.cleanUp()
    }

    @Test
    fun `applyFeedback이 SCALE_NOT_FOUND로 실패하면 먼저 저장한 피드백도 롤백되고 대기 목록에 그대로 남는다`() {
        // 내 스케일이 없어요. 피드백은 saveAndFlush로 먼저 들어간 뒤 applyFeedback에서 실패해요
        val brunch = fixtures.appointment("성수 브런치", OffsetDateTime.now(SEOUL).minusDays(1), joined = mapOf(ME to 4))

        assertThatThrownBy { feedbackService.submit(ME, brunch, FeedbackAnswer.MORE) }
            .isInstanceOfSatisfying(ApiException::class.java) {
                assertThat(it.errorCode).isEqualTo(ErrorCode.SCALE_NOT_FOUND)
            }

        assertThat(fixtures.feedbackRows()).isEmpty()
        assertThat(feedbackService.findPending(ME).map { it.appointmentId }).containsExactly(brunch)
    }

    @Test
    fun `같은 약속에 동시에 두 번 보내면 하나만 저장하고 보정도 한 번이며 나머지는 409로 바꾼다`() {
        val brunch = fixtures.appointment("성수 브런치", OffsetDateTime.now(SEOUL).minusDays(1), joined = mapOf(ME to 4))
        fixtures.scale(ME)
        // 내 user_scales 행을 잠가 두면 먼저 들어간 요청은 보정을 반영하는 단계에서 기다려요.
        // 그사이 다른 요청은 중복 확인을 지나 INSERT에서 앞 요청의 행을 기다리다가, 잠금을 풀면 UQ 위반을 만나요
        val locked = CountDownLatch(1)
        val release = CountDownLatch(1)
        val executor = Executors.newFixedThreadPool(3)

        val results =
            try {
                val lock =
                    executor.submit {
                        TransactionTemplate(transactionManager).executeWithoutResult {
                            jdbcTemplate.queryForList("SELECT * FROM user_scales WHERE user_id = ? FOR UPDATE", ME)
                            locked.countDown()
                            release.await(10, TimeUnit.SECONDS)
                        }
                    }
                locked.await(10, TimeUnit.SECONDS)
                val submits =
                    listOf(FeedbackAnswer.MORE, FeedbackAnswer.LESS).map { answer ->
                        executor.submit<Result<Any>> { runCatching { feedbackService.submit(ME, brunch, answer) } }
                    }
                // 두 요청이 각자 기다리는 자리까지 가게 잠깐 둬요
                Thread.sleep(500)
                release.countDown()
                lock.get(10, TimeUnit.SECONDS)
                submits.map { it.get(10, TimeUnit.SECONDS) }
            } finally {
                release.countDown()
                executor.shutdownNow()
            }

        assertThat(results.count { it.isSuccess }).isEqualTo(1)
        val failure = results.single { it.isFailure }.exceptionOrNull()
        assertThat(failure).isInstanceOfSatisfying(ApiException::class.java) {
            assertThat(it.errorCode).isEqualTo(ErrorCode.FEEDBACK_ALREADY_SUBMITTED)
        }
        val saved = fixtures.feedbackRows().single()
        // 저장된 쪽의 답만 보정값에 반영돼요 (more +0.2, less −0.2)
        assertThat(fixtures.feedbackOffset(ME)).isEqualTo(if (saved.third == "more") 0.2 else -0.2)
    }

    companion object {
        private const val ME = 1L
    }
}
