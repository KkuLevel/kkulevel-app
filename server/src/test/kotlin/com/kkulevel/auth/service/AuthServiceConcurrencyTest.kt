package com.kkulevel.auth.service

import com.kkulevel.auth.dto.AuthResponse
import com.kkulevel.support.IntegrationTest
import com.kkulevel.support.TestIdTokens
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** 같은 소셜 계정으로 첫 로그인이 동시에 들어오는 경우 (#140). 앱에서 로그인 버튼을 빠르게 두 번 누르면 생겨요. */
@IntegrationTest
class AuthServiceConcurrencyTest(
    @Autowired private val authService: AuthService,
) {
    @Test
    fun `같은 소셜 계정으로 동시에 처음 로그인해도 모두 같은 계정으로 로그인된다`() {
        val idToken = TestIdTokens.kakao(TestIdTokens.newSubject())
        val start = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(REQUESTS)
        try {
            val futures =
                (1..REQUESTS).map {
                    pool.submit<AuthResponse> {
                        start.await()
                        authService.loginWithOAuth("kakao", idToken, null)
                    }
                }
            start.countDown()
            val results = futures.map { it.get(30, TimeUnit.SECONDS) }

            assertThat(results.map { it.user.id }.distinct()).hasSize(1)
            assertThat(results.count { it.user.isNew }).isEqualTo(1)
            assertThat(results.map { it.accessToken }.distinct()).hasSize(REQUESTS)
        } finally {
            pool.shutdownNow()
        }
    }

    companion object {
        // 로그인 하나가 DB 연결을 두 개(로그인 트랜잭션, 세션 저장) 써서, 연결 풀(10개)보다 넉넉히 적게 보내요
        private const val REQUESTS = 6
    }
}
