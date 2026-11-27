package com.kkulevel.auth.dto

import com.fasterxml.jackson.annotation.JsonProperty
import com.kkulevel.auth.domain.LoginType
import com.kkulevel.auth.domain.User
import jakarta.validation.constraints.AssertTrue
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

/** `POST /auth/oauth/{provider}` 요청. 제공자 SDK가 준 ID Token을 그대로 보내요. */
data class OAuthLoginRequest(
    @field:NotBlank @field:Size(max = 8192)
    val idToken: String,
    /** 로그인할 때 SDK에 넘긴 nonce. 보냈으면 ID Token의 `nonce`와 같아야 해요. */
    @field:Size(max = 255)
    val nonce: String? = null,
)

/** `POST /auth/signup` 요청 (01-B 이메일 가입). */
data class SignupRequest(
    @field:NotBlank @field:Email @field:Size(max = 320)
    val email: String,
    @field:Size(min = 8, max = 64)
    val password: String,
    @field:NotBlank @field:Size(min = 2, max = 10)
    val nickname: String,
    @field:AssertTrue(message = "terms must be agreed")
    val termsAgreed: Boolean,
)

/** `POST /auth/login` 요청 (01-A 이메일 로그인). */
data class LoginRequest(
    @field:NotBlank @field:Size(max = 320)
    val email: String,
    @field:NotBlank @field:Size(max = 64)
    val password: String,
)

/** 로그인·가입 응답. `access_token`은 세션 ID예요. */
data class AuthResponse(
    val accessToken: String,
    val tokenType: String = "Bearer",
    val user: AuthUserResponse,
)

data class AuthUserResponse(
    val id: Long,
    /** 소셜로 처음 가입하면 없어요 (null). 앱은 01-C로 보내요. */
    val nickname: String?,
    val onboarded: Boolean,
    /** 이번 요청에서 계정이 처음 만들어졌는지 */
    @get:JsonProperty("is_new")
    val isNew: Boolean,
)

/** `GET /users/me`, `PATCH /users/me` 응답. */
data class MeResponse(
    val id: Long,
    val nickname: String?,
    val profileImagePath: String?,
    val loginType: LoginType,
    val onboarded: Boolean,
    val termsAgreed: Boolean,
) {
    companion object {
        fun of(
            user: User,
            onboarded: Boolean,
        ) = MeResponse(
            id = user.id,
            nickname = user.nickname,
            profileImagePath = user.profileImagePath,
            loginType = user.loginType,
            onboarded = onboarded,
            termsAgreed = user.termsAgreedAt != null,
        )
    }
}

/** `PATCH /users/me` 요청. 보낸 필드만 바꿔요. */
data class UpdateMeRequest(
    @field:Size(min = 2, max = 10)
    val nickname: String? = null,
    @field:Size(min = 1, max = 255)
    val profileImagePath: String? = null,
    /** 01-C 약관 동의. `true`일 때만 동의 시각을 남겨요. */
    val termsAgreed: Boolean? = null,
)
