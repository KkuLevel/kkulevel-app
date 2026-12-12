package com.kkulevel.support

import com.kkulevel.common.event.UserWithdrawnEvent
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.event.EventListener
import java.util.concurrent.ConcurrentHashMap

/**
 * 탈퇴 이벤트 리스너가 실패하는 경우를 테스트해요. [failFor]에 넣은 사용자가 탈퇴하면 리스너 하나가 예외를 던져요.
 * 테스트마다 빈을 바꾸면 컨텍스트가 새로 떠서, 모든 `@IntegrationTest`가 같이 쓰는 설정에 넣어 뒀어요.
 */
object TestWithdrawalFailures {
    val failFor: MutableSet<Long> = ConcurrentHashMap.newKeySet()
}

@TestConfiguration(proxyBeanMethods = false)
class TestWithdrawalFailuresConfiguration {
    @Bean
    fun failingWithdrawalListener() = FailingWithdrawalListener()
}

class FailingWithdrawalListener {
    @EventListener
    fun onUserWithdrawn(event: UserWithdrawnEvent) {
        check(event.userId !in TestWithdrawalFailures.failFor) { "test listener failed for user ${event.userId}" }
    }
}
