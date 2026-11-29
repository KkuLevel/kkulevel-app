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
) {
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
