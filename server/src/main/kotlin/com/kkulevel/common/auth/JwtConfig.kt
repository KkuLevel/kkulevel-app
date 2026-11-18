package com.kkulevel.common.auth

import com.kkulevel.common.config.KkulevelProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator
import org.springframework.security.oauth2.jose.jws.MacAlgorithm
import org.springframework.security.oauth2.jwt.JwtClaimNames
import org.springframework.security.oauth2.jwt.JwtClaimValidator
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.security.oauth2.jwt.JwtValidators
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder
import java.time.Instant
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

/**
 * 액세스 토큰 규칙: HS256, `sub` = user_id(숫자), `exp` 필수.
 * 토큰 발급(auth 기능)도 [jwtSecretKey]를 그대로 써서 서명해요.
 */
@Configuration
class JwtConfig {
    @Bean
    fun jwtSecretKey(properties: KkulevelProperties): SecretKey =
        SecretKeySpec(properties.jwt.secret.toByteArray(Charsets.UTF_8), "HmacSHA256")

    @Bean
    fun jwtDecoder(jwtSecretKey: SecretKey): JwtDecoder {
        val decoder =
            NimbusJwtDecoder
                .withSecretKey(jwtSecretKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build()
        decoder.setJwtValidator(
            DelegatingOAuth2TokenValidator(
                // 만료 시각 검사 (exp가 지났으면 거절)
                JwtValidators.createDefault(),
                // exp가 아예 없는 토큰도 거절
                JwtClaimValidator<Instant>(JwtClaimNames.EXP) { exp: Instant? -> exp != null },
                // sub는 user_id라서 숫자여야 해요
                JwtClaimValidator<String>(JwtClaimNames.SUB) { sub: String? -> sub?.toLongOrNull() != null },
            ),
        )
        return decoder
    }
}
