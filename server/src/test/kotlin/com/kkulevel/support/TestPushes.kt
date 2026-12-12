package com.kkulevel.support

import com.kkulevel.notify.service.PushMessage
import com.kkulevel.notify.service.PushResult
import com.kkulevel.notify.service.PushSender
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Primary
import java.util.concurrent.CopyOnWriteArrayList

/**
 * API 테스트에서 실제로 푸시가 나갔는지 확인해요. 보내지 않고 [calls]에 기록만 해요.
 * 테스트마다 빈을 바꾸면 컨텍스트가 새로 떠서, 모든 `@IntegrationTest`가 같이 쓰는 설정에 넣어 뒀어요.
 * 확인하는 테스트는 시작할 때 [calls]를 비워요. 설정 클래스가 만든 원래 발송기는 `@Qualifier("pushSender")`로 받아요.
 */
object TestPushes {
    val calls: MutableList<Pair<List<String>, PushMessage>> = CopyOnWriteArrayList()
}

@TestConfiguration(proxyBeanMethods = false)
class TestPushesConfiguration {
    @Bean
    @Primary
    fun recordingPushSender(): PushSender = TestPushSender()
}

class TestPushSender : PushSender {
    override fun send(
        tokens: List<String>,
        message: PushMessage,
    ): PushResult {
        TestPushes.calls += tokens to message
        return PushResult(sent = tokens.distinct().size, invalidTokens = emptyList())
    }
}
