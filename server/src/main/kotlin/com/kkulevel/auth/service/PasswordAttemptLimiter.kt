package com.kkulevel.auth.service

import com.kkulevel.common.config.KkulevelProperties
import com.kkulevel.common.error.ApiException
import com.kkulevel.common.error.ErrorCode
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.util.Collections

/**
 * 이메일·비밀번호 변경에서 지금 비밀번호를 틀린 횟수를 계정마다 세요 (#315).
 * [KkulevelProperties.RateLimit.passwordFailureWindow] 안에 [KkulevelProperties.RateLimit.passwordMaxFailures]번 틀리면
 * [KkulevelProperties.RateLimit.passwordLockDuration] 동안 비밀번호를 확인하지 않고 429 `RATE_LIMITED`로 거절해요.
 * 잠금 중에는 맞는 비밀번호도 거절해요. 그래야 잠금 중에 대입한 비밀번호가 맞았는지 알 수 없어요.
 *
 * IP별 제한([com.kkulevel.common.auth.LoginRateLimitFilter])은 IP를 바꾸면 피할 수 있어서, 세션을 가로챈 사람이
 * IP를 바꿔 가며 대입하는 걸 계정 단위로 막아요.
 * 기록은 서버 메모리에만 둬요 (서버 1대). 재시작하면 지워지고, [KkulevelProperties.RateLimit.passwordMaxAccounts]개를 넘으면
 * 지난 기록부터 지워요. 잠긴 기록은 모두 잠겨 있을 때만 가장 오래 안 쓴 것부터 지워요.
 */
@Component
class PasswordAttemptLimiter(
    properties: KkulevelProperties,
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(javaClass)
    private val limit = properties.rateLimit

    private val attempts: MutableMap<Long, Attempts> =
        Collections.synchronizedMap(
            object : LinkedHashMap<Long, Attempts>(INITIAL_CAPACITY, LOAD_FACTOR, true) {
                override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, Attempts>): Boolean {
                    if (size <= limit.passwordMaxAccounts) return false
                    // 넘치면 방금 넣은 기록을 빼고 지난 기록 → 잠기지 않은 기록 → 가장 오래 안 쓴 기록 순서로 하나 지워요.
                    // 다른 계정을 많이 틀려서 잠긴 계정의 기록을 밀어내지 못하게요
                    val now = clock.instant()
                    val older = entries.asSequence().take(size - 1)
                    val victim =
                        older.firstOrNull { it.value.isStale(now) }
                            ?: older.firstOrNull { it.value.lockedUntil == null }
                            ?: return true
                    remove(victim.key)
                    return false
                }
            },
        )

    /** 잠겨 있으면 429 `RATE_LIMITED`와 남은 시간(`Retry-After`)을 던져요. 비밀번호를 확인하기 전에 불러요. */
    fun checkNotLocked(userId: Long) {
        val now = clock.instant()
        val lockedUntil =
            synchronized(attempts) {
                val current = attempts[userId] ?: return
                if (current.isStale(now)) {
                    attempts.remove(userId)
                    return
                }
                current.lockedUntil ?: return
            }
        throw ApiException(ErrorCode.RATE_LIMITED, "too many wrong passwords", retryAfter = Duration.between(now, lockedUntil))
    }

    /** 지금 비밀번호가 틀렸을 때 불러요. 한도에 닿으면 잠가요. */
    fun recordFailure(userId: Long) {
        val now = clock.instant()
        val locked =
            synchronized(attempts) {
                val current = attempts[userId]?.takeUnless { it.isStale(now) } ?: Attempts(windowStart = now)
                val failures = current.failures + 1
                val next =
                    if (failures >= limit.passwordMaxFailures) {
                        current.copy(failures = failures, lockedUntil = now.plus(limit.passwordLockDuration))
                    } else {
                        current.copy(failures = failures)
                    }
                attempts[userId] = next
                next.lockedUntil != null
            }
        // 사용자 id만 남겨요. 누가 대입하는지 보려면 proxy 접근 로그를 같이 봐요
        if (locked) log.warn("password attempts locked for user {}", userId)
    }

    /** 지금 비밀번호가 맞았을 때 불러요. 틀린 횟수를 지워요. */
    fun reset(userId: Long) {
        attempts.remove(userId)
    }

    private data class Attempts(
        val windowStart: Instant,
        val failures: Int = 0,
        val lockedUntil: Instant? = null,
    )

    // 잠금이 풀렸거나, 잠기지 않은 채 세는 시간이 지났으면 지난 기록이에요
    private fun Attempts.isStale(now: Instant): Boolean =
        lockedUntil?.let { !now.isBefore(it) } ?: !now.isBefore(windowStart.plus(limit.passwordFailureWindow))

    private companion object {
        const val INITIAL_CAPACITY = 256
        const val LOAD_FACTOR = 0.75f
    }
}
