package com.kkulevel.common.config

import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.validation.annotation.Validated

/**
 * application.yml의 `kkulevel.*` 값이에요. 환경 변수는 여기로만 받고 코드에서 직접 읽지 않아요.
 * 값이 비어 있으면 앱이 뜨지 않아요.
 */
@Validated
@ConfigurationProperties(prefix = "kkulevel")
data class KkulevelProperties(
    @field:Valid val jwt: Jwt,
    @field:Valid val fcm: Fcm,
    @field:Valid val photo: Photo,
) {
    data class Jwt(
        /** HS256 서명 키 (`JWT_SECRET`). 32바이트 이상이어야 해요. */
        @field:NotBlank
        @field:Size(min = 32, message = "JWT_SECRET must be at least 32 characters")
        val secret: String,
    )

    data class Fcm(
        /** Firebase 서비스 계정 키 파일 위치 (`FCM_CREDENTIALS_PATH`) */
        @field:NotBlank val credentialsPath: String,
    )

    data class Photo(
        /** 사진 저장 폴더 (`PHOTO_DIR`) */
        @field:NotBlank val dir: String,
    )
}
