package com.kkulevel.auth.domain

import com.fasterxml.jackson.annotation.JsonValue
import jakarta.persistence.AttributeConverter
import jakarta.persistence.Converter

/** 가입 방법. JSON과 DB에는 소문자(`kakao` 등)로 나가요. */
enum class LoginType(
    @get:JsonValue val value: String,
) {
    EMAIL("email"),
    KAKAO("kakao"),
    GOOGLE("google"),
    APPLE("apple"),
    ;

    companion object {
        fun from(value: String): LoginType =
            entries.firstOrNull { it.value == value }
                ?: throw IllegalArgumentException("login_type must be one of ${entries.map { it.value }}")
    }
}

@Converter(autoApply = true)
class LoginTypeConverter : AttributeConverter<LoginType, String> {
    override fun convertToDatabaseColumn(attribute: LoginType): String = attribute.value

    override fun convertToEntityAttribute(dbData: String): LoginType = LoginType.from(dbData)
}

/** 지금 받는 소셜 로그인 제공자. `POST /auth/oauth/{provider}`의 경로 값이에요. */
enum class OAuthProvider(
    val value: String,
    val loginType: LoginType,
) {
    KAKAO("kakao", LoginType.KAKAO),
    GOOGLE("google", LoginType.GOOGLE),
    ;

    companion object {
        /** 모르는 제공자면 `null` (애플은 나중에 추가해요). */
        fun fromOrNull(value: String): OAuthProvider? = entries.firstOrNull { it.value == value }
    }
}
