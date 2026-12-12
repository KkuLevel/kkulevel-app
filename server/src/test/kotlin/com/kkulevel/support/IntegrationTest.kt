package com.kkulevel.support

import com.kkulevel.TestcontainersConfiguration
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.test.context.ActiveProfiles

/**
 * API 테스트에 붙여요. 앱 전체를 띄우고 MockMvc와 Testcontainers PostgreSQL을 써요.
 * 설정이 모두 같아서 테스트 클래스들이 Spring 컨텍스트와 DB 컨테이너 하나를 같이 써요.
 * 테스트마다 다른 설정(@MockitoBean 등)을 더하면 컨텍스트가 새로 떠서 느려져요.
 */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(
    TestcontainersConfiguration::class,
    TestTokensConfiguration::class,
    TestIdTokensConfiguration::class,
    TestWithdrawalFailuresConfiguration::class,
    TestPushesConfiguration::class,
    TestClockConfiguration::class,
)
annotation class IntegrationTest
