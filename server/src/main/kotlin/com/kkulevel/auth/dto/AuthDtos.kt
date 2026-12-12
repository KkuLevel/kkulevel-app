package com.kkulevel.auth.dto

import com.fasterxml.jackson.annotation.JsonIgnore
import com.fasterxml.jackson.annotation.JsonProperty
import com.kkulevel.auth.domain.LoginType
import com.kkulevel.auth.domain.User
import io.swagger.v3.oas.annotations.media.Schema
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

/** `POST /auth/signup` 요청 (01-B 이메일 가입). 닉네임은 앞뒤 공백을 지운 뒤 2~10자인지 서비스에서 봐요. */
data class SignupRequest(
    @field:NotBlank @field:Email @field:Size(max = 320)
    val email: String,
    @field:Size(min = 8, max = 64)
    val password: String,
    @field:NotBlank @field:Size(min = 2, max = 10)
    val nickname: String,
    @field:AssertTrue(message = "terms must be agreed")
    val termsAgreed: Boolean,
) {
    /** bcrypt는 72바이트까지만 받아요. 한글은 한 글자가 3바이트라 64자 안에서도 넘을 수 있어요 (넘으면 500이었어요) */
    @get:JsonIgnore
    @get:AssertTrue(message = "password must be at most $PASSWORD_MAX_BYTES bytes in UTF-8")
    val isPasswordWithinBcryptLimit: Boolean
        get() = password.toByteArray(Charsets.UTF_8).size <= PASSWORD_MAX_BYTES

    companion object {
        const val PASSWORD_MAX_BYTES = 72
    }
}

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
    @field:Schema(description = "가입한 이메일. 이메일로 가입한 계정만 있고 소셜 계정은 null이에요", example = "a@example.com")
    val email: String?,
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
            email = user.email,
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

/** 다른 기능이 쓰는 탈퇴하지 않은 사용자 요약이에요 (internal-api §8). 닉네임은 가입 직후에는 null일 수 있어요. */
data class ActiveUser(
    val id: Long,
    val nickname: String?,
)

/** `PUT /users/me/email` 요청 (12 계정). 이메일 가입 계정만 바꿀 수 있어요. */
@Schema(description = "이메일 변경")
data class ChangeEmailRequest(
    @field:Schema(description = "새 이메일. 가입과 같이 소문자로 바꿔 저장해요", maxLength = 320, example = "new@example.com")
    @field:NotBlank
    @field:Email
    @field:Size(max = 320)
    val email: String,
    @field:Schema(description = "지금 비밀번호")
    @field:NotBlank
    @field:Size(max = 64)
    val currentPassword: String,
)

/** `PUT /users/me/password` 요청 (12 계정). 이메일 가입 계정만 바꿀 수 있어요. */
@Schema(description = "비밀번호 변경")
data class ChangePasswordRequest(
    @field:Schema(description = "지금 비밀번호")
    @field:NotBlank
    @field:Size(max = 64)
    val currentPassword: String,
    @field:Schema(description = "새 비밀번호. 가입과 같이 8~64자, UTF-8 72바이트 이하예요", minLength = 8, maxLength = 64)
    @field:Size(min = 8, max = 64)
    val newPassword: String,
) {
    /** 가입과 같은 bcrypt 72바이트 제한이에요 ([SignupRequest.isPasswordWithinBcryptLimit]) */
    @get:JsonIgnore
    @get:AssertTrue(message = "password must be at most ${SignupRequest.PASSWORD_MAX_BYTES} bytes in UTF-8")
    val isNewPasswordWithinBcryptLimit: Boolean
        get() = newPassword.toByteArray(Charsets.UTF_8).size <= SignupRequest.PASSWORD_MAX_BYTES
}
