package com.kkulevel.common.config

import com.kkulevel.TestcontainersConfiguration
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.TestPropertySource
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get

// 인증 요청이 없는 별도 컨텍스트예요. TestTokens의 전역 발급기를 덮어쓰지 않아요.
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration::class)
@TestPropertySource(
    properties = ["springdoc.api-docs.enabled=false", "springdoc.swagger-ui.enabled=false"],
)
class OpenApiDisabledTest(
    @Autowired private val mockMvc: MockMvc,
) {
    @Test
    fun `운영처럼 문서를 비활성화해도 서버가 시작하고 health가 UP이다`() {
        mockMvc.get("/actuator/health").andExpect {
            status { isOk() }
            jsonPath("$.status") { value("UP") }
        }
    }

    @Test
    fun `문서를 비활성화하면 OpenAPI와 Swagger 경로를 제공하지 않는다`() {
        for (path in listOf("/v3/api-docs", "/swagger-ui.html", "/swagger-ui/index.html")) {
            mockMvc.get(path).andExpect { status { isNotFound() } }
        }
    }
}
