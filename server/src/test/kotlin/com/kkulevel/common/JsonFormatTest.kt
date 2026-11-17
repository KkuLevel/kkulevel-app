package com.kkulevel.common

import com.kkulevel.support.IntegrationTest
import com.kkulevel.support.TestTokens
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post

@IntegrationTest
class JsonFormatTest(
    @Autowired private val mockMvc: MockMvc,
) {
    @Test
    fun `요청과 응답의 JSON 필드는 snake_case다`() {
        mockMvc
            .post("/test-only/samples") {
                header("Authorization", TestTokens.bearer(userId = 7))
                contentType = MediaType.APPLICATION_JSON
                content = """{"display_name": "jongwon", "level": 3}"""
            }.andExpect {
                status { isOk() }
                jsonPath("$.owner_id") { value(7) }
                jsonPath("$.display_name") { value("jongwon") }
                jsonPath("$.level") { value(3) }
                jsonPath("$.created_at") { exists() }
                jsonPath("$.ownerId") { doesNotExist() }
                jsonPath("$.displayName") { doesNotExist() }
                jsonPath("$.createdAt") { doesNotExist() }
            }
    }

    @Test
    fun `시각은 Asia_Seoul 기준 ISO 8601로 내보낸다`() {
        mockMvc
            .post("/test-only/samples") {
                header("Authorization", TestTokens.bearer())
                contentType = MediaType.APPLICATION_JSON
                content = """{"display_name": "jongwon", "level": 3}"""
            }.andExpect {
                status { isOk() }
                // 컨트롤러는 2026-11-17T01:00Z를 돌려줘요
                jsonPath("$.created_at") { value("2026-11-17T10:00:00+09:00") }
            }
    }

    @Test
    fun `목록 응답은 items로 감싼다`() {
        mockMvc
            .get("/test-only/samples") {
                header("Authorization", TestTokens.bearer())
            }.andExpect {
                status { isOk() }
                jsonPath("$.items.length()") { value(2) }
                jsonPath("$.items[0].sample_id") { value(1) }
            }
    }
}
