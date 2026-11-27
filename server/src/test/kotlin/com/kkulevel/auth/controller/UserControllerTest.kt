package com.kkulevel.auth.controller

import com.kkulevel.support.IntegrationTest
import com.kkulevel.support.TestIdTokens
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.patch
import org.springframework.test.web.servlet.post
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper
import java.time.OffsetDateTime

@IntegrationTest
class UserControllerTest(
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val objectMapper: ObjectMapper,
    @Autowired private val jdbcTemplate: JdbcTemplate,
) {
    /** 카카오로 로그인한 응답 (`access_token`, `user`) */
    private fun kakaoLogin(subject: String = TestIdTokens.newSubject()): JsonNode {
        val response =
            mockMvc
                .post("/auth/oauth/kakao") {
                    contentType = MediaType.APPLICATION_JSON
                    content = objectMapper.writeValueAsString(mapOf("id_token" to TestIdTokens.kakao(subject)))
                }.andReturn()
                .response
        return objectMapper.readTree(response.contentAsString)
    }

    private fun JsonNode.bearer() = "Bearer ${this["access_token"].asString()}"

    @Test
    fun `내 정보를 돌려준다`() {
        val login = kakaoLogin()

        mockMvc.get("/users/me") { header("Authorization", login.bearer()) }.andExpect {
            status { isOk() }
            jsonPath("$.id") { value(login["user"]["id"].asLong()) }
            jsonPath("$.login_type") { value("kakao") }
            jsonPath("$.onboarded") { value(false) }
            jsonPath("$.terms_agreed") { value(false) }
            jsonPath("$.nickname") { doesNotExist() }
        }
    }

    @Test
    fun `스케일이 있으면 onboarded가 true다`() {
        val login = kakaoLogin()
        jdbcTemplate.update(
            "INSERT INTO user_scales (user_id, a, b, feedback_offset, updated_at) VALUES (?, 1.0, 0.0, 0.0, ?)",
            login["user"]["id"].asLong(),
            OffsetDateTime.now(),
        )

        mockMvc.get("/users/me") { header("Authorization", login.bearer()) }.andExpect {
            jsonPath("$.onboarded") { value(true) }
        }
    }

    @Test
    fun `01-C에서 닉네임과 약관 동의를 저장한다`() {
        val login = kakaoLogin()

        mockMvc
            .patch("/users/me") {
                header("Authorization", login.bearer())
                contentType = MediaType.APPLICATION_JSON
                content = """{"nickname": "  꾸밈초보 ", "terms_agreed": true}"""
            }.andExpect {
                status { isOk() }
                jsonPath("$.nickname") { value("꾸밈초보") }
                jsonPath("$.terms_agreed") { value(true) }
            }
    }

    @Test
    fun `닉네임이 2~10자가 아니면 400`() {
        val login = kakaoLogin()

        listOf("가", "가나다라마바사아자차카", "   가   ").forEach { nickname ->
            mockMvc
                .patch("/users/me") {
                    header("Authorization", login.bearer())
                    contentType = MediaType.APPLICATION_JSON
                    content = objectMapper.writeValueAsString(mapOf("nickname" to nickname))
                }.andExpect { status { isBadRequest() } }
        }
    }

    @Test
    fun `탈퇴하면 모든 기기 토큰이 401이고 다시 로그인하면 새 계정이다`() {
        val subject = TestIdTokens.newSubject()
        val phone = kakaoLogin(subject)
        val tablet = kakaoLogin(subject)

        mockMvc.delete("/users/me") { header("Authorization", phone.bearer()) }.andExpect { status { isNoContent() } }

        mockMvc.get("/users/me") { header("Authorization", phone.bearer()) }.andExpect { status { isUnauthorized() } }
        mockMvc.get("/users/me") { header("Authorization", tablet.bearer()) }.andExpect { status { isUnauthorized() } }

        val again = kakaoLogin(subject)
        org.assertj.core.api.Assertions
            .assertThat(again["user"]["is_new"].asBoolean())
            .isTrue()
        org.assertj.core.api.Assertions
            .assertThat(again["user"]["id"].asLong())
            .isNotEqualTo(phone["user"]["id"].asLong())
    }

    @Test
    fun `토큰 없이 내 정보를 부르면 401`() {
        mockMvc.get("/users/me").andExpect { status { isUnauthorized() } }
    }
}
