package com.kkulevel.common.error

import com.kkulevel.support.IntegrationTest
import com.kkulevel.support.TestTokens
import org.hamcrest.Matchers.containsString
import org.hamcrest.Matchers.not
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post

@IntegrationTest
class ErrorResponseTest(
    @Autowired private val mockMvc: MockMvc,
) {
    @Test
    fun `검증에 실패하면 400과 INVALID_REQUEST, snake_case 필드 이름을 돌려준다`() {
        mockMvc
            .post("/test-only/samples") {
                header("Authorization", TestTokens.bearer())
                contentType = MediaType.APPLICATION_JSON
                content = """{"display_name": "", "level": 6}"""
            }.andExpect {
                status { isBadRequest() }
                jsonPath("$.error.code") { value("INVALID_REQUEST") }
                jsonPath("$.error.message") { value(containsString("display_name:")) }
                jsonPath("$.error.message") { value(containsString("level:")) }
            }
    }

    @Test
    fun `JSON 형식이 깨지면 400과 INVALID_REQUEST를 돌려준다`() {
        mockMvc
            .post("/test-only/samples") {
                header("Authorization", TestTokens.bearer())
                contentType = MediaType.APPLICATION_JSON
                content = """{"display_name": """
            }.andExpect {
                status { isBadRequest() }
                jsonPath("$.error.code") { value("INVALID_REQUEST") }
            }
    }

    @Test
    fun `ApiException은 ErrorCode의 상태와 코드로 바뀐다`() {
        mockMvc
            .get("/test-only/not-found") {
                header("Authorization", TestTokens.bearer())
            }.andExpect {
                status { isNotFound() }
                jsonPath("$.error.code") { value("NOT_FOUND") }
                jsonPath("$.error.message") { value("sample 99 not found") }
            }
    }

    @Test
    fun `예상하지 못한 예외는 500과 INTERNAL_ERROR를 돌려주고 예외 내용을 숨긴다`() {
        mockMvc
            .get("/test-only/unexpected") {
                header("Authorization", TestTokens.bearer())
            }.andExpect {
                status { isInternalServerError() }
                jsonPath("$.error.code") { value("INTERNAL_ERROR") }
                jsonPath("$.error.message") { value("internal server error") }
                jsonPath("$.trace") { doesNotExist() }
                content { string(not(containsString("internal detail"))) }
            }
    }

    @Test
    fun `없는 경로는 404와 NOT_FOUND를 돌려준다`() {
        mockMvc
            .get("/test-only/nothing-here") {
                header("Authorization", TestTokens.bearer())
            }.andExpect {
                status { isNotFound() }
                jsonPath("$.error.code") { value("NOT_FOUND") }
            }
    }

    @Test
    fun `허용하지 않는 메서드는 405와 METHOD_NOT_ALLOWED를 돌려준다`() {
        mockMvc
            .delete("/test-only/me") {
                header("Authorization", TestTokens.bearer())
            }.andExpect {
                status { isMethodNotAllowed() }
                jsonPath("$.error.code") { value("METHOD_NOT_ALLOWED") }
            }
    }
}
