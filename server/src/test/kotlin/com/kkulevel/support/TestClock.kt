package com.kkulevel.support

import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Primary
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * API 테스트에서 시간이 지난 뒤를 확인해요. 앱의 `Clock` 빈은 실제 시각에 [advance]로 더한 만큼을 돌려주고,
 * [freeze]하면 그 시각에 멈춰요.
 * `Clock` 빈을 주입받는 코드(계정별 비밀번호 잠금 등)만 이 시계를 써요. 세션 만료는 따르지 않아요:
 * 절대 만료(`AbsoluteSessionTimeoutFilter`)는 자기 `Clock.systemUTC()`를, 유휴 만료는 Spring Session이 실제 시각을 써요.
 * 테스트마다 빈을 바꾸면 컨텍스트가 새로 떠서, 모든 `@IntegrationTest`가 같이 쓰는 설정에 넣어 뒀어요.
 * 시간을 옮기거나 멈춘 테스트는 끝날 때 [reset]해요.
 */
object TestClock {
    @Volatile
    private var offset: Duration = Duration.ZERO

    @Volatile
    private var frozenAt: Instant? = null

    fun advance(duration: Duration) {
        offset = offset.plus(duration)
    }

    /** 지금 시각에 멈춰요. 그 뒤로는 [advance]한 만큼만 움직여요. */
    fun freeze() {
        frozenAt = Instant.now()
    }

    fun reset() {
        offset = Duration.ZERO
        frozenAt = null
    }

    internal fun instant(): Instant = (frozenAt ?: Instant.now()).plus(offset)
}

@TestConfiguration(proxyBeanMethods = false)
class TestClockConfiguration {
    @Bean
    @Primary
    fun testClock(): Clock = MovableClock(ZoneOffset.UTC)
}

private class MovableClock(
    private val zone: ZoneId,
) : Clock() {
    override fun getZone(): ZoneId = zone

    override fun withZone(zone: ZoneId): Clock = MovableClock(zone)

    override fun instant(): Instant = TestClock.instant()
}
