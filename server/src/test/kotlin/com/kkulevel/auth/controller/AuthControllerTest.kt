package com.kkulevel.auth.controller

import com.kkulevel.support.IntegrationTest
import com.kkulevel.support.TestIdTokens
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import tools.jackson.databind.ObjectMapper
import java.time.Instant
import java.util.UUID

@IntegrationTest
class AuthControllerTest(
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val objectMapper: ObjectMapper,
) {
    private fun oauth(
        provider: String,
        idToken: String,
        nonce: String? = null,
    ): ResultActionsDsl =
        mockMvc.post("/auth/oauth/$provider") {
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("id_token" to idToken, "nonce" to nonce))
        }

    private fun ResultActionsDsl.accessToken(): String =
        objectMapper.readTree(andReturn().response.contentAsString)["access_token"].asString()

    private fun expectInvalidIdToken(actions: ResultActionsDsl) {
        actions.andExpect {
            status { isUnauthorized() }
            jsonPath("$.error.code") { value("AUTH_ID_TOKEN_INVALID") }
        }
    }

    @Test
    fun `카카오로 처음 로그인하면 계정을 만들고 세션 토큰을 준다`() {
        oauth("kakao", TestIdTokens.kakao()).andExpect {
            status { isOk() }
            jsonPath("$.access_token") { isNotEmpty() }
            jsonPath("$.token_type") { value("Bearer") }
            jsonPath("$.user.is_new") { value(true) }
            jsonPath("$.user.onboarded") { value(false) }
            jsonPath("$.user.nickname") { doesNotExist() }
        }
    }

    @Test
    fun `같은 계정으로 다시 로그인하면 같은 사용자에 새 세션 토큰을 준다`() {
        val subject = TestIdTokens.newSubject()
        val first = oauth("kakao", TestIdTokens.kakao(subject))
        val firstBody = objectMapper.readTree(first.andReturn().response.contentAsString)
        val second = oauth("kakao", TestIdTokens.kakao(subject)).andExpect { jsonPath("$.user.is_new") { value(false) } }
        val secondBody = objectMapper.readTree(second.andReturn().response.contentAsString)

        assertThat(secondBody["user"]["id"].asLong()).isEqualTo(firstBody["user"]["id"].asLong())
        assertThat(secondBody["access_token"].asString()).isNotEqualTo(firstBody["access_token"].asString())
    }

    @Test
    fun `카카오와 구글의 같은 sub는 다른 계정이다`() {
        val subject = TestIdTokens.newSubject()
        val kakao = objectMapper.readTree(oauth("kakao", TestIdTokens.kakao(subject)).andReturn().response.contentAsString)
        val google = objectMapper.readTree(oauth("google", TestIdTokens.google(subject)).andReturn().response.contentAsString)

        assertThat(google["user"]["is_new"].asBoolean()).isTrue()
        assertThat(google["user"]["id"].asLong()).isNotEqualTo(kakao["user"]["id"].asLong())
    }

    @Test
    fun `구글은 https 없는 발급자(accounts google com)도 받는다`() {
        oauth("google", TestIdTokens.google(issuer = "accounts.google.com")).andExpect { status { isOk() } }
    }

    @Test
    fun `로그인으로 받은 토큰으로 보호된 API를 부를 수 있다`() {
        val token = oauth("kakao", TestIdTokens.kakao()).accessToken()

        mockMvc.get("/users/me") { header("Authorization", "Bearer $token") }.andExpect { status { isOk() } }
    }

    @Test
    fun `다른 키로 서명한 ID Token은 401`() {
        expectInvalidIdToken(oauth("kakao", TestIdTokens.kakao(signingKey = TestIdTokens.otherKeyPair.private)))
    }

    @Test
    fun `HS256으로 바꿔 서명한 ID Token은 401`() {
        expectInvalidIdToken(oauth("kakao", TestIdTokens.hs256()))
    }

    @Test
    fun `서명 없는(alg none) ID Token은 401`() {
        expectInvalidIdToken(oauth("kakao", TestIdTokens.unsigned()))
    }

    @Test
    fun `발급자가 다르면 401`() {
        expectInvalidIdToken(oauth("kakao", TestIdTokens.kakao(issuer = "https://evil.example.com")))
    }

    @Test
    fun `다른 앱에 발급된(aud가 다른) ID Token은 401`() {
        expectInvalidIdToken(oauth("kakao", TestIdTokens.kakao(audience = "someone-elses-app")))
    }

    @Test
    fun `구글 토큰을 카카오로 보내면 401`() {
        expectInvalidIdToken(oauth("kakao", TestIdTokens.google()))
    }

    @Test
    fun `만료된 ID Token은 401`() {
        expectInvalidIdToken(oauth("kakao", TestIdTokens.kakao(expiresAt = Instant.now().minusSeconds(120))))
    }

    @Test
    fun `nonce가 맞으면 로그인된다`() {
        oauth("kakao", TestIdTokens.kakao(nonce = "n-123"), nonce = "n-123").andExpect { status { isOk() } }
    }

    @Test
    fun `nonce가 다르거나 한쪽에만 있으면 401`() {
        expectInvalidIdToken(oauth("kakao", TestIdTokens.kakao(nonce = "n-123"), nonce = "n-999"))
        expectInvalidIdToken(oauth("kakao", TestIdTokens.kakao(nonce = "n-123")))
        expectInvalidIdToken(oauth("kakao", TestIdTokens.kakao(), nonce = "n-123"))
    }

    @Test
    fun `지원하지 않는 제공자는 400`() {
        oauth("apple", TestIdTokens.kakao()).andExpect {
            status { isBadRequest() }
            jsonPath("$.error.code") { value("AUTH_PROVIDER_UNSUPPORTED") }
        }
    }

    @Test
    fun `id_token이 비어 있으면 400`() {
        oauth("kakao", "").andExpect { status { isBadRequest() } }
    }

    @Test
    fun `이메일로 가입하고 로그인한다`() {
        val email = "user-${UUID.randomUUID()}@example.com"
        signup(email).andExpect {
            status { isCreated() }
            jsonPath("$.user.nickname") { value("꾸밈초보") }
            jsonPath("$.user.is_new") { value(true) }
        }

        login(email.uppercase(), "password-1234").andExpect {
            status { isOk() }
            jsonPath("$.user.is_new") { value(false) }
        }
    }

    @Test
    fun `이미 가입한 이메일은 409`() {
        val email = "dup-${UUID.randomUUID()}@example.com"
        signup(email)

        signup(email).andExpect {
            status { isConflict() }
            jsonPath("$.error.code") { value("AUTH_EMAIL_TAKEN") }
        }
    }

    @Test
    fun `약관에 동의하지 않으면 가입할 수 없다`() {
        mockMvc
            .post("/auth/signup") {
                contentType = MediaType.APPLICATION_JSON
                content =
                    objectMapper.writeValueAsString(
                        mapOf(
                            "email" to "no-terms@example.com",
                            "password" to "password-1234",
                            "nickname" to "꾸밈",
                            "terms_agreed" to false,
                        ),
                    )
            }.andExpect { status { isBadRequest() } }
    }

    @Test
    fun `UTF-8로 72바이트가 넘는 비밀번호는 400이고 72바이트까지는 가입된다`() {
        // 한글은 한 글자가 3바이트예요. 25자는 64자 제한 안이지만 75바이트라 bcrypt가 받지 못해요
        signup("long-pw-${UUID.randomUUID()}@example.com", password = "가".repeat(25)).andExpect {
            status { isBadRequest() }
            jsonPath("$.error.code") { value("INVALID_REQUEST") }
        }

        val email = "pw72-${UUID.randomUUID()}@example.com"
        signup(email, password = "가".repeat(24)).andExpect { status { isCreated() } }
        login(email, "가".repeat(24)).andExpect { status { isOk() } }
    }

    @Test
    fun `가입 닉네임도 앞뒤 공백을 지운 뒤 2~10자여야 한다`() {
        signup("short-nick-${UUID.randomUUID()}@example.com", nickname = " a ").andExpect {
            status { isBadRequest() }
            jsonPath("$.error.code") { value("INVALID_REQUEST") }
        }

        signup("trim-nick-${UUID.randomUUID()}@example.com", nickname = "  꾸밈  ").andExpect {
            status { isCreated() }
            jsonPath("$.user.nickname") { value("꾸밈") }
        }
    }

    @Test
    fun `비밀번호가 틀리거나 없는 이메일이면 같은 401을 준다`() {
        val email = "login-${UUID.randomUUID()}@example.com"
        signup(email)

        listOf(login(email, "wrong-password"), login("nobody-${UUID.randomUUID()}@example.com", "password-1234")).forEach {
            it.andExpect {
                status { isUnauthorized() }
                jsonPath("$.error.code") { value("AUTH_INVALID_CREDENTIALS") }
            }
        }
    }

    @Test
    fun `로그아웃하면 그 토큰은 401이고 다른 기기 토큰은 그대로다`() {
        val subject = TestIdTokens.newSubject()
        val phone = oauth("kakao", TestIdTokens.kakao(subject)).accessToken()
        val tablet = oauth("kakao", TestIdTokens.kakao(subject)).accessToken()

        mockMvc.post("/auth/logout") { header("Authorization", "Bearer $phone") }.andExpect { status { isNoContent() } }

        mockMvc.get("/users/me") { header("Authorization", "Bearer $phone") }.andExpect { status { isUnauthorized() } }
        mockMvc.get("/users/me") { header("Authorization", "Bearer $tablet") }.andExpect { status { isOk() } }
    }

    @Test
    fun `토큰 없이 로그아웃하면 401`() {
        mockMvc.post("/auth/logout").andExpect { status { isUnauthorized() } }
    }

    private fun signup(
        email: String,
        password: String = "password-1234",
        nickname: String = "꾸밈초보",
    ): ResultActionsDsl =
        mockMvc.post("/auth/signup") {
            contentType = MediaType.APPLICATION_JSON
            content =
                objectMapper.writeValueAsString(
                    mapOf("email" to email, "password" to password, "nickname" to nickname, "terms_agreed" to true),
                )
        }

    private fun login(
        email: String,
        password: String,
    ): ResultActionsDsl =
        mockMvc.post("/auth/login") {
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("email" to email, "password" to password))
        }
}
