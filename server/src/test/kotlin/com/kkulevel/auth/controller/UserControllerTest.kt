package com.kkulevel.auth.controller

import com.kkulevel.support.IntegrationTest
import com.kkulevel.support.TestIdTokens
import com.kkulevel.support.TestTokens
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.patch
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.put
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper
import java.time.OffsetDateTime
import java.util.UUID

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
            jsonPath("$.email") { value(null) }
        }
    }

    @Test
    fun `이메일 계정의 내 정보에는 가입한 이메일이 있다`() {
        val email = newEmail()
        val token = signup(email)

        mockMvc.get("/users/me") { header("Authorization", token) }.andExpect {
            status { isOk() }
            jsonPath("$.login_type") { value("email") }
            jsonPath("$.email") { value(email) }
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

    @Test
    fun `비밀번호를 바꾸면 새 비밀번호로 로그인되고 지금 세션만 남는다`() {
        val email = newEmail()
        val phone = signup(email)
        val tablet = loginBearer(email, PASSWORD)

        changePassword(phone, PASSWORD, "new-password-5678").andExpect { status { isNoContent() } }

        mockMvc.get("/users/me") { header("Authorization", phone) }.andExpect { status { isOk() } }
        mockMvc.get("/users/me") { header("Authorization", tablet) }.andExpect { status { isUnauthorized() } }
        login(email, "new-password-5678").andExpect { status { isOk() } }
        login(email, PASSWORD).andExpect {
            status { isUnauthorized() }
            jsonPath("$.error.code") { value("AUTH_INVALID_CREDENTIALS") }
        }
    }

    @Test
    fun `새 비밀번호가 지금과 같으면 400이고 다른 세션도 그대로다`() {
        val email = newEmail()
        val phone = signup(email)
        val tablet = loginBearer(email, PASSWORD)

        changePassword(phone, PASSWORD, PASSWORD).andExpect {
            status { isBadRequest() }
            jsonPath("$.error.code") { value("INVALID_REQUEST") }
        }

        mockMvc.get("/users/me") { header("Authorization", tablet) }.andExpect { status { isOk() } }
    }

    @Test
    fun `토큰 없이 이메일·비밀번호를 바꾸면 401`() {
        mockMvc
            .put("/users/me/email") {
                contentType = MediaType.APPLICATION_JSON
                content = objectMapper.writeValueAsString(mapOf("email" to newEmail(), "current_password" to PASSWORD))
            }.andExpect { status { isUnauthorized() } }
        mockMvc
            .put("/users/me/password") {
                contentType = MediaType.APPLICATION_JSON
                content = objectMapper.writeValueAsString(mapOf("current_password" to PASSWORD, "new_password" to "new-password-5678"))
            }.andExpect { status { isUnauthorized() } }
    }

    @Test
    fun `탈퇴한 사용자의 세션으로 이메일·비밀번호를 바꾸면 401`() {
        val signup = signupResponse(newEmail())
        mockMvc.delete("/users/me") { header("Authorization", signup.bearer()) }.andExpect { status { isNoContent() } }
        // 탈퇴하면 세션이 모두 지워져서, 세션은 남았는데 사용자가 탈퇴한 경우를 직접 만들어요
        val leftover = TestTokens.bearer(signup["user"]["id"].asLong())

        changePassword(leftover, PASSWORD, "new-password-5678").andExpect {
            status { isUnauthorized() }
            jsonPath("$.error.code") { value("UNAUTHORIZED") }
        }
        changeEmail(leftover, newEmail(), PASSWORD).andExpect {
            status { isUnauthorized() }
            jsonPath("$.error.code") { value("UNAUTHORIZED") }
        }
    }

    @Test
    fun `지금 비밀번호가 틀리면 400 AUTH_WRONG_PASSWORD이고 아무것도 바뀌지 않는다`() {
        val email = newEmail()
        val phone = signup(email)
        val tablet = loginBearer(email, PASSWORD)

        changePassword(phone, "wrong-password", "new-password-5678").andExpect {
            status { isBadRequest() }
            jsonPath("$.error.code") { value("AUTH_WRONG_PASSWORD") }
        }
        changeEmail(phone, newEmail(), "wrong-password").andExpect {
            status { isBadRequest() }
            jsonPath("$.error.code") { value("AUTH_WRONG_PASSWORD") }
        }

        mockMvc.get("/users/me") { header("Authorization", tablet) }.andExpect {
            status { isOk() }
            jsonPath("$.email") { value(email) }
        }
        login(email, PASSWORD).andExpect { status { isOk() } }
    }

    @Test
    fun `소셜 계정은 이메일과 비밀번호를 바꿀 수 없다`() {
        val token = kakaoLogin().bearer()

        changePassword(token, PASSWORD, "new-password-5678").andExpect {
            status { isForbidden() }
            jsonPath("$.error.code") { value("AUTH_NOT_EMAIL_ACCOUNT") }
        }
        changeEmail(token, newEmail(), PASSWORD).andExpect {
            status { isForbidden() }
            jsonPath("$.error.code") { value("AUTH_NOT_EMAIL_ACCOUNT") }
        }
    }

    @Test
    fun `이메일을 바꾸면 소문자로 바꾼 새 이메일로 로그인된다`() {
        val email = newEmail()
        val token = signup(email)
        val tablet = loginBearer(email, PASSWORD)
        val newEmail = newEmail()

        changeEmail(token, newEmail.uppercase(), PASSWORD).andExpect {
            status { isOk() }
            jsonPath("$.email") { value(newEmail) }
            jsonPath("$.login_type") { value("email") }
        }

        mockMvc.get("/users/me") { header("Authorization", token) }.andExpect { jsonPath("$.email") { value(newEmail) } }
        // 이메일 변경은 세션을 끊지 않아요
        mockMvc.get("/users/me") { header("Authorization", tablet) }.andExpect {
            status { isOk() }
            jsonPath("$.email") { value(newEmail) }
        }
        login(newEmail, PASSWORD).andExpect { status { isOk() } }
        login(email, PASSWORD).andExpect { status { isUnauthorized() } }
    }

    @Test
    fun `이미 가입된 이메일로 바꾸면 409이고 지금과 같은 이메일이면 400`() {
        val taken = newEmail()
        signup(taken)
        val email = newEmail()
        val token = signup(email)

        changeEmail(token, taken, PASSWORD).andExpect {
            status { isConflict() }
            jsonPath("$.error.code") { value("AUTH_EMAIL_TAKEN") }
        }
        changeEmail(token, email.uppercase(), PASSWORD).andExpect {
            status { isBadRequest() }
            jsonPath("$.error.code") { value("INVALID_REQUEST") }
        }
    }

    @Test
    fun `이메일·비밀번호 변경 요청 형식이 틀리면 400`() {
        val token = signup(newEmail())

        listOf("not-an-email", " ", "a".repeat(310) + "@example.com").forEach { email ->
            changeEmail(token, email, PASSWORD).andExpect {
                status { isBadRequest() }
                jsonPath("$.error.code") { value("INVALID_REQUEST") }
            }
        }
        // 가입과 같이 8~64자, UTF-8 72바이트 이하예요
        listOf("short", "a".repeat(65), "가".repeat(25)).forEach { newPassword ->
            changePassword(token, PASSWORD, newPassword).andExpect {
                status { isBadRequest() }
                jsonPath("$.error.code") { value("INVALID_REQUEST") }
            }
        }
        changePassword(token, "", "new-password-5678").andExpect { status { isBadRequest() } }
        changeEmail(token, newEmail(), "").andExpect { status { isBadRequest() } }
    }

    private fun newEmail() = "account-${UUID.randomUUID()}@example.com"

    /** 이메일로 가입하고 `Bearer <access_token>`을 돌려줘요. */
    private fun signup(email: String): String = signupResponse(email).bearer()

    /** 이메일로 가입한 응답 (`access_token`, `user`) */
    private fun signupResponse(email: String): JsonNode {
        val response =
            mockMvc
                .post("/auth/signup") {
                    contentType = MediaType.APPLICATION_JSON
                    content =
                        objectMapper.writeValueAsString(
                            mapOf("email" to email, "password" to PASSWORD, "nickname" to "꾸밈초보", "terms_agreed" to true),
                        )
                }.andExpect { status { isCreated() } }
                .andReturn()
                .response
        return objectMapper.readTree(response.contentAsString)
    }

    private fun login(
        email: String,
        password: String,
    ): ResultActionsDsl =
        mockMvc.post("/auth/login") {
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("email" to email, "password" to password))
        }

    private fun loginBearer(
        email: String,
        password: String,
    ): String {
        val response = login(email, password).andExpect { status { isOk() } }.andReturn().response
        return objectMapper.readTree(response.contentAsString).bearer().also { assertThat(it).isNotBlank() }
    }

    private fun changePassword(
        bearer: String,
        currentPassword: String,
        newPassword: String,
    ): ResultActionsDsl =
        mockMvc.put("/users/me/password") {
            header("Authorization", bearer)
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("current_password" to currentPassword, "new_password" to newPassword))
        }

    private fun changeEmail(
        bearer: String,
        email: String,
        currentPassword: String,
    ): ResultActionsDsl =
        mockMvc.put("/users/me/email") {
            header("Authorization", bearer)
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("email" to email, "current_password" to currentPassword))
        }

    private companion object {
        const val PASSWORD = "password-1234"
    }
}
