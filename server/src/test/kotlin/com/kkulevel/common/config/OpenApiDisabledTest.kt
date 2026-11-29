package com.kkulevel.common.config

import com.kkulevel.support.IntegrationTest
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.test.context.TestPropertySource
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get

@IntegrationTest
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
