package com.kkulevel.common.config

import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.validation.annotation.Validated
import java.time.Duration

/**
 * application.yml의 `kkulevel.*` 값이에요. 환경 변수는 여기로만 받고 코드에서 직접 읽지 않아요.
 * 값이 비어 있으면 앱이 뜨지 않아요.
 */
@Validated
@ConfigurationProperties(prefix = "kkulevel")
data class KkulevelProperties(
    @field:Valid val session: Session,
    @field:Valid val fcm: Fcm,
    @field:Valid val photo: Photo,
    @field:Valid val oauth: OAuth = OAuth(),
) {
    /**
     * 소셜 로그인 ID Token 검증 기준 (CLAUDE.md §5). 발급자와 공개 키 주소는 제공자가 정한 값이라 코드에 둬요.
     * client id는 환경 변수로 받고, 비어 있으면 그 제공자 로그인을 쓰지 않아요 (503).
     */
    data class OAuth(
        @field:Valid val kakao: Provider =
            Provider(
                issuers = listOf("https://kauth.kakao.com"),
                jwkSetUri = "https://kauth.kakao.com/.well-known/jwks.json",
            ),
        @field:Valid val google: Provider =
            Provider(
                issuers = listOf("https://accounts.google.com", "accounts.google.com"),
                jwkSetUri = "https://www.googleapis.com/oauth2/v3/certs",
            ),
    ) {
        data class Provider(
            /** ID Token의 `aud`로 받아 줄 값 (카카오 앱 키 `KAKAO_CLIENT_IDS`, 구글 웹 클라이언트 ID `GOOGLE_CLIENT_IDS`). 쉼표로 여러 개 */
            val clientIds: List<String> = emptyList(),
            /** ID Token의 `iss`로 받아 줄 값 */
            val issuers: List<String>,
            /** 서명 공개 키(JWKS) 주소 */
            @field:NotBlank val jwkSetUri: String,
        ) {
            val enabledClientIds: List<String> get() = clientIds.map { it.trim() }.filter { it.isNotEmpty() }
        }
    }

    data class Session(
        /** 로그인한 지 이만큼 지나면 계속 쓰고 있어도 세션을 끝내요 (절대 만료). 유휴 만료는 `spring.session.timeout` */
        val absoluteTimeout: Duration,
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
