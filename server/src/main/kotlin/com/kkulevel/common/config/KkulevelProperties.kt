package com.kkulevel.common.config

import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Positive
import org.hibernate.validator.constraints.time.DurationMin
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
    @field:Valid val rateLimit: RateLimit = RateLimit(),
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

    /**
     * 로그인·회원가입과 이메일·비밀번호 변경 요청 횟수 제한.
     * IP별 제한은 common/auth/LoginRateLimitFilter, 계정별 지금 비밀번호 틀린 횟수 제한은 auth/service/PasswordAttemptLimiter예요.
     */
    data class RateLimit(
        /** IP 하나가 1분에 보낼 수 있는 로그인·회원가입·소셜 로그인·이메일 변경·비밀번호 변경 요청 수 (합쳐서 셈) */
        @field:Positive val loginPerMinute: Long = 10,
        /** 메모리에 기록해 둘 IP 수. 넘으면 가장 오래 안 쓴 IP부터 지워요 */
        @field:Positive val maxClients: Int = 10_000,
        /** 이메일·비밀번호 변경에서 계정 하나가 [passwordFailureWindow] 안에 지금 비밀번호를 이만큼 틀리면 잠가요 */
        @field:Positive val passwordMaxFailures: Int = 5,
        /** 틀린 횟수를 세는 시간. 첫 번째로 틀린 때부터 이만큼 지나면 다시 0부터 세요 */
        @field:DurationMin(seconds = 1) val passwordFailureWindow: Duration = Duration.ofMinutes(15),
        /** 잠금 시간. 이 동안은 비밀번호를 확인하지 않고 429예요 */
        @field:DurationMin(seconds = 1) val passwordLockDuration: Duration = Duration.ofMinutes(15),
        /** 메모리에 기록해 둘 계정 수. 넘으면 가장 오래 안 쓴 계정부터 지워요 */
        @field:Positive val passwordMaxAccounts: Int = 10_000,
    )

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
        val cleanup: Cleanup = Cleanup(),
    ) {
        /** 탈퇴한 사용자의 사진 폴더 정리 (photo/service/PhotoFileCleaner) */
        data class Cleanup(
            /** 기동 때와 매일 4시(KST)에 정리할지 (`PHOTO_CLEANUP_ENABLED`). 끄면 아무것도 지우지 않아요 */
            val enabled: Boolean = true,
        )
    }
}
