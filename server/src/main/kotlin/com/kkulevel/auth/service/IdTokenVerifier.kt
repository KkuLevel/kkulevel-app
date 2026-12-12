package com.kkulevel.auth.service

import com.kkulevel.auth.domain.OAuthProvider
import com.kkulevel.common.config.KkulevelProperties
import com.kkulevel.common.error.ApiException
import com.kkulevel.common.error.ErrorCode
import org.springframework.http.client.SimpleClientHttpRequestFactory
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator
import org.springframework.security.oauth2.core.OAuth2Error
import org.springframework.security.oauth2.core.OAuth2TokenValidator
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm
import org.springframework.security.oauth2.jwt.BadJwtException
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.jwt.JwtClaimNames
import org.springframework.security.oauth2.jwt.JwtException
import org.springframework.security.oauth2.jwt.JwtTimestampValidator
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder
import org.springframework.stereotype.Component
import org.springframework.web.client.RestTemplate
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap

/** 검증을 통과한 ID Token에서 쓰는 값. 클라이언트가 보낸 다른 값(이메일, 닉네임)은 믿지 않아요. */
data class VerifiedIdToken(
    val subject: String,
)

/**
 * 제공자 ID Token의 서명 공개 키(JWKS)로 디코더를 만들어요. 테스트에서는 테스트용 키로 바꿔 끼워요.
 * 디코더는 RS256만 받아요 (`alg: none`, HS256 같은 다른 알고리즘은 서명 검증에서 거절돼요).
 */
fun interface IdTokenKeySource {
    fun decoder(jwkSetUri: String): NimbusJwtDecoder
}

/** 제공자의 JWKS 주소에서 공개 키를 받아요. 응답이 느리면 기다리지 않게 타임아웃을 걸어요. */
@Component
class RemoteIdTokenKeySource : IdTokenKeySource {
    private val restTemplate =
        RestTemplate(
            SimpleClientHttpRequestFactory().apply {
                setConnectTimeout(Duration.ofSeconds(3))
                setReadTimeout(Duration.ofSeconds(5))
            },
        )

    override fun decoder(jwkSetUri: String): NimbusJwtDecoder =
        NimbusJwtDecoder
            .withJwkSetUri(jwkSetUri)
            .jwsAlgorithm(SignatureAlgorithm.RS256)
            .restOperations(restTemplate)
            .build()
}

/**
 * 카카오·구글 ID Token을 검증해요 (CLAUDE.md §5 표).
 * 서명(RS256), `iss`, `aud`, `exp`(시계 오차 30초), `sub`, `nonce`를 확인해요. ID Token 파서는 직접 짜지 않아요.
 */
@Component
class IdTokenVerifier(
    private val properties: KkulevelProperties,
    private val keySource: IdTokenKeySource,
) {
    private val decoders = ConcurrentHashMap<OAuthProvider, NimbusJwtDecoder>()

    /**
     * @throws ApiException `AUTH_ID_TOKEN_INVALID`(401) 검증 실패, `AUTH_PROVIDER_UNAVAILABLE`(503) 설정이 없거나 공개 키를 못 받음
     */
    fun verify(
        provider: OAuthProvider,
        idToken: String,
        nonce: String?,
    ): VerifiedIdToken {
        val settings = settingsOf(provider)
        if (settings.enabledClientIds.isEmpty()) {
            throw ApiException(ErrorCode.AUTH_PROVIDER_UNAVAILABLE, "${provider.value} login is not configured")
        }
        val decoder = decoders.computeIfAbsent(provider) { build(settings) }
        val jwt =
            try {
                decoder.decode(idToken)
            } catch (e: BadJwtException) {
                // 서명·형식·만료·iss·aud 실패. 토큰 내용은 로그와 응답에 남기지 않아요
                throw ApiException(ErrorCode.AUTH_ID_TOKEN_INVALID)
            } catch (e: JwtException) {
                // 공개 키를 받지 못한 경우 등 제공자 쪽 문제
                throw ApiException(ErrorCode.AUTH_PROVIDER_UNAVAILABLE, "${provider.value} keys are unavailable")
            }
        val tokenNonce = jwt.getClaimAsString(NONCE)
        // 앱이 nonce를 보냈으면 같아야 하고, 안 보냈는데 토큰에 있으면 다른 로그인에서 가로챈 토큰일 수 있어서 거절해요
        if (tokenNonce != nonce) throw ApiException(ErrorCode.AUTH_ID_TOKEN_INVALID, "nonce mismatch")
        // sub가 비어 있지 않은지는 위 검증(requireClaim SUB)에서 확인했어요
        return VerifiedIdToken(subject = requireNotNull(jwt.subject))
    }

    private fun settingsOf(provider: OAuthProvider): KkulevelProperties.OAuth.Provider =
        when (provider) {
            OAuthProvider.KAKAO -> properties.oauth.kakao
            OAuthProvider.GOOGLE -> properties.oauth.google
        }

    private fun build(settings: KkulevelProperties.OAuth.Provider): NimbusJwtDecoder =
        keySource.decoder(settings.jwkSetUri).apply {
            setJwtValidator(
                DelegatingOAuth2TokenValidator(
                    JwtTimestampValidator(CLOCK_SKEW),
                    requireClaim(JwtClaimNames.EXP) { it.expiresAt != null },
                    requireClaim(JwtClaimNames.SUB) { !it.subject.isNullOrBlank() },
                    requireClaim(JwtClaimNames.ISS) { it.getClaimAsString(JwtClaimNames.ISS) in settings.issuers },
                    requireClaim(JwtClaimNames.AUD) { jwt -> jwt.audience.orEmpty().any { it in settings.enabledClientIds } },
                ),
            )
        }

    private fun requireClaim(
        claim: String,
        isValid: (Jwt) -> Boolean,
    ): OAuth2TokenValidator<Jwt> =
        OAuth2TokenValidator { jwt ->
            if (isValid(jwt)) {
                OAuth2TokenValidatorResult.success()
            } else {
                OAuth2TokenValidatorResult.failure(OAuth2Error("invalid_token", "invalid $claim", null))
            }
        }

    companion object {
        private const val NONCE = "nonce"
        private val CLOCK_SKEW: Duration = Duration.ofSeconds(30)
    }
}
