package com.kkulevel.support

import com.kkulevel.common.auth.SessionTokenService
import org.springframework.beans.factory.InitializingBean
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean

/**
 * 테스트용 액세스 토큰(세션 ID)을 만들어요. 실제 로그인과 같은 [SessionTokenService]로 세션을 만들어요.
 * 앱이 떠 있어야 해서 `@IntegrationTest`가 붙은 테스트에서만 써요.
 *
 * ```
 * mockMvc.get("/appointments/1") { header("Authorization", TestTokens.bearer(userId = 1)) }
 * ```
 */
object TestTokens {
    internal lateinit var sessions: SessionTokenService

    /** [userId]로 로그인한 세션을 만들고 세션 ID를 돌려줘요. */
    fun create(userId: Long = 1): String = sessions.issue(userId)

    fun bearer(userId: Long = 1): String = "Bearer ${create(userId)}"
}

/** 앱이 뜰 때 [TestTokens]에 [SessionTokenService]를 넣어 줘요. `@IntegrationTest`가 import해요. */
@TestConfiguration(proxyBeanMethods = false)
class TestTokensConfiguration {
    @Bean
    fun testTokensInitializer(sessions: SessionTokenService) = InitializingBean { TestTokens.sessions = sessions }
}
