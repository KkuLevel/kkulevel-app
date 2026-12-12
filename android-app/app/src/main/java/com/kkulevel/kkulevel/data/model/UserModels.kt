package com.kkulevel.kkulevel.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class LoginType {
    @SerialName("email")
    EMAIL,

    @SerialName("kakao")
    KAKAO,

    @SerialName("google")
    GOOGLE,

    @SerialName("apple")
    APPLE,
}

/** `GET`·`PATCH /users/me`의 응답 */
@Serializable
data class MeResponse(
    @SerialName("id") val id: Long,
    @SerialName("nickname") val nickname: String? = null,
    @SerialName("profile_image_path") val profileImagePath: String? = null,
    @SerialName("login_type") val loginType: LoginType,
    /** 이메일 가입 계정만 값이 있고 소셜 계정은 null이에요 */
    @SerialName("email") val email: String? = null,
    @SerialName("onboarded") val onboarded: Boolean,
    @SerialName("terms_agreed") val termsAgreed: Boolean,
)

/** `PATCH /users/me`. 보낸 필드만 바뀌어요. 01-C는 nickname과 termsAgreed = true를 보내요. */
@Serializable
data class UpdateMeRequest(
    @SerialName("nickname") val nickname: String? = null,
    @SerialName("profile_image_path") val profileImagePath: String? = null,
    @SerialName("terms_agreed") val termsAgreed: Boolean? = null,
)
