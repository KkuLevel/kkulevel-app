package com.kkulevel

import com.kkulevel.support.IntegrationTest
import com.kkulevel.support.TestTokens
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get

@IntegrationTest
class KkulevelApplicationTests(
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val jdbcTemplate: JdbcTemplate,
) {
    @Test
    fun `앱이 뜨면 Flyway 기준선 마이그레이션이 적용된다`() {
        val versions =
            jdbcTemplate.queryForList(
                "SELECT version FROM flyway_schema_history WHERE success ORDER BY installed_rank",
                String::class.java,
            )

        assertThat(versions).contains("1")
    }

    @Test
    fun `헬스 체크는 토큰 없이 200과 UP을 돌려준다`() {
        mockMvc.get("/actuator/health").andExpect {
            status { isOk() }
            jsonPath("$.status") { value("UP") }
        }
    }

    @Test
    fun `actuator는 health만 열려 있다`() {
        mockMvc
            .get("/actuator/env") {
                header("Authorization", TestTokens.bearer())
            }.andExpect {
                status { isNotFound() }
            }
    }

    @Test
    fun `API 문서는 토큰 없이 열린다`() {
        mockMvc.get("/v3/api-docs").andExpect {
            status { isOk() }
            jsonPath("$.components.securitySchemes.bearerAuth.scheme") { value("bearer") }
        }
    }
}
