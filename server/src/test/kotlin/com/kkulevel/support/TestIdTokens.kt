package com.kkulevel.support

import com.kkulevel.auth.service.IdTokenKeySource
import com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.JWSHeader
import com.nimbusds.jose.crypto.MACSigner
import com.nimbusds.jose.crypto.RSASSASigner
import com.nimbusds.jwt.JWTClaimsSet
import com.nimbusds.jwt.PlainJWT
import com.nimbusds.jwt.SignedJWT
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Primary
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.interfaces.RSAPublicKey
import java.time.Instant
import java.util.Date
import java.util.UUID

/**
 * 테스트용 카카오·구글 ID Token을 만들어요. 실제 제공자 대신 이 테스트 키로 서명하고 검증해요.
 * client id는 src/test/resources/application-test.yml의 `kkulevel.oauth.*.client-ids`와 같아요.
 */
object TestIdTokens {
    const val KAKAO_CLIENT_ID = "test-kakao-app-key"
    const val GOOGLE_CLIENT_ID = "test-google-client-id"
    const val KAKAO_ISSUER = "https://kauth.kakao.com"
    const val GOOGLE_ISSUER = "https://accounts.google.com"

    /** 검증에 쓰는 키 (테스트용 JWKS) */
    val keyPair: KeyPair = rsaKeyPair()

    /** 다른 키. 서명 위조 테스트에 써요 */
    val otherKeyPair: KeyPair = rsaKeyPair()

    fun newSubject(): String = "sub-${UUID.randomUUID()}"

    fun kakao(
        subject: String = newSubject(),
        nonce: String? = null,
        issuer: String = KAKAO_ISSUER,
        audience: String = KAKAO_CLIENT_ID,
        expiresAt: Instant = Instant.now().plusSeconds(600),
        signingKey: PrivateKey = keyPair.private,
    ): String = sign(claims(subject, nonce, issuer, audience, expiresAt), signingKey)

    fun google(
        subject: String = newSubject(),
        nonce: String? = null,
        issuer: String = GOOGLE_ISSUER,
        audience: String = GOOGLE_CLIENT_ID,
    ): String = sign(claims(subject, nonce, issuer, audience, Instant.now().plusSeconds(600)), keyPair.private)

    /** RS256 대신 HS256으로 서명한 토큰 (알고리즘 바꿔치기) */
    fun hs256(subject: String = newSubject()): String {
        val jwt =
            SignedJWT(JWSHeader(JWSAlgorithm.HS256), claims(subject, null, KAKAO_ISSUER, KAKAO_CLIENT_ID, Instant.now().plusSeconds(600)))
        jwt.sign(MACSigner("0123456789abcdef0123456789abcdef".toByteArray()))
        return jwt.serialize()
    }

    /** 서명 없는 토큰 (`alg: none`) */
    fun unsigned(subject: String = newSubject()): String =
        PlainJWT(claims(subject, null, KAKAO_ISSUER, KAKAO_CLIENT_ID, Instant.now().plusSeconds(600))).serialize()

    private fun claims(
        subject: String,
        nonce: String?,
        issuer: String,
        audience: String,
        expiresAt: Instant,
    ): JWTClaimsSet =
        JWTClaimsSet
            .Builder()
            .subject(subject)
            .issuer(issuer)
            .audience(audience)
            .issueTime(Date.from(Instant.now().minusSeconds(5)))
            .expirationTime(Date.from(expiresAt))
            .apply { nonce?.let { claim("nonce", it) } }
            .build()

    private fun sign(
        claims: JWTClaimsSet,
        key: PrivateKey,
    ): String {
        val jwt = SignedJWT(JWSHeader(JWSAlgorithm.RS256), claims)
        jwt.sign(RSASSASigner(key))
        return jwt.serialize()
    }

    private fun rsaKeyPair(): KeyPair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
}

/** 제공자 JWKS 대신 [TestIdTokens.keyPair]의 공개 키로 검증하게 바꿔요. `@IntegrationTest`가 import해요. */
@TestConfiguration(proxyBeanMethods = false)
class TestIdTokensConfiguration {
    @Bean
    @Primary
    fun testIdTokenKeySource() =
        IdTokenKeySource {
            NimbusJwtDecoder
                .withPublicKey(TestIdTokens.keyPair.public as RSAPublicKey)
                .signatureAlgorithm(SignatureAlgorithm.RS256)
                .build()
        }
}
