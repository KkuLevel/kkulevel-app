package com.kkulevel.auth.service

import com.kkulevel.common.config.KkulevelProperties
import com.kkulevel.common.error.ApiException
import com.kkulevel.common.error.ErrorCode
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatCode
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/** 계정별 지금 비밀번호 틀린 횟수 제한 (#315). API로 확인하기 어려운 세는 시간과 기록 정리를 봐요 */
class PasswordAttemptLimiterTest {
    private val clock = MutableClock()
    private val limiter =
        PasswordAttemptLimiter(
            KkulevelProperties(
                session = KkulevelProperties.Session(absoluteTimeout = Duration.ofDays(30)),
                fcm = KkulevelProperties.Fcm(credentialsPath = "unused"),
                photo = KkulevelProperties.Photo(dir = "unused"),
                rateLimit =
                    KkulevelProperties.RateLimit(
                        passwordMaxFailures = 3,
                        passwordFailureWindow = WINDOW,
                        passwordLockDuration = LOCK,
                        passwordMaxAccounts = 2,
                    ),
            ),
            clock,
        )

    @Test
    fun `한도만큼 틀리면 잠그고 남은 시간을 돌려준다`() {
        repeat(3) {
            assertNotLocked(USER)
            limiter.recordFailure(USER)
        }
        clock.advance(Duration.ofSeconds(90))

        assertThatThrownBy { limiter.checkNotLocked(USER) }
            .isInstanceOfSatisfying(ApiException::class.java) {
                assertThat(it.errorCode).isEqualTo(ErrorCode.RATE_LIMITED)
                assertThat(it.retryAfter).isEqualTo(LOCK.minusSeconds(90))
            }
    }

    @Test
    fun `첫 번째로 틀린 때부터 세는 시간이 지나면 다시 0부터 센다`() {
        limiter.recordFailure(USER)
        limiter.recordFailure(USER)
        clock.advance(WINDOW)
        limiter.recordFailure(USER)
        limiter.recordFailure(USER)

        assertNotLocked(USER)
    }

    @Test
    fun `잠금이 풀린 뒤에는 다시 0부터 센다`() {
        repeat(3) { limiter.recordFailure(USER) }
        clock.advance(LOCK)
        assertNotLocked(USER)

        limiter.recordFailure(USER)
        limiter.recordFailure(USER)
        assertNotLocked(USER)
    }

    @Test
    fun `성공하면 틀린 횟수를 지운다`() {
        repeat(2) { limiter.recordFailure(USER) }
        limiter.reset(USER)
        repeat(2) { limiter.recordFailure(USER) }

        assertNotLocked(USER)
    }

    @Test
    fun `기록하는 계정 수가 넘치면 잠긴 기록보다 지난 기록부터 지운다`() {
        lock(USER)
        clock.advance(Duration.ofMinutes(1))
        limiter.recordFailure(OTHER)
        clock.advance(WINDOW) // OTHER는 세는 시간이 지났고 USER는 아직 잠겨 있어요

        limiter.recordFailure(THIRD) // passwordMaxAccounts=2라 하나를 지워요

        assertLocked(USER)
    }

    @Test
    fun `지난 기록이 없으면 잠긴 기록보다 잠기지 않은 기록부터 지운다`() {
        lock(USER)
        limiter.recordFailure(OTHER)
        limiter.recordFailure(THIRD) // OTHER 기록이 지워져요

        assertLocked(USER)
        // OTHER 기록이 남아 있었다면 3번째에서 잠겨요
        limiter.recordFailure(OTHER)
        limiter.recordFailure(OTHER)
        assertNotLocked(OTHER)
    }

    @Test
    fun `모두 잠겨 있으면 가장 오래 안 쓴 기록부터 지운다`() {
        lock(USER)
        lock(OTHER)
        lock(THIRD) // THIRD를 넣을 때 USER 기록이 지워져요

        assertNotLocked(USER)
        assertLocked(OTHER)
        assertLocked(THIRD)
    }

    private fun lock(userId: Long) = repeat(3) { limiter.recordFailure(userId) }

    private fun assertLocked(userId: Long) {
        assertThatThrownBy { limiter.checkNotLocked(userId) }.isInstanceOf(ApiException::class.java)
    }

    private fun assertNotLocked(userId: Long) {
        assertThatCode { limiter.checkNotLocked(userId) }.doesNotThrowAnyException()
    }

    private class MutableClock(
        private var now: Instant = Instant.parse("2026-12-13T00:00:00Z"),
    ) : Clock() {
        fun advance(duration: Duration) {
            now = now.plus(duration)
        }

        override fun getZone(): ZoneId = ZoneOffset.UTC

        override fun withZone(zone: ZoneId): Clock = this

        override fun instant(): Instant = now
    }

    private companion object {
        const val USER = 1L
        const val OTHER = 2L
        const val THIRD = 3L
        val WINDOW: Duration = Duration.ofMinutes(15)

        // 잠금이 세는 시간보다 길어야 "지난 기록과 잠긴 기록이 같이 있는" 경우를 만들 수 있어요
        val LOCK: Duration = Duration.ofMinutes(30)
    }
}
