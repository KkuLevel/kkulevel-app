package com.kkulevel.support

import com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.JWSHeader
import com.nimbusds.jose.crypto.MACSigner
import com.nimbusds.jwt.JWTClaimsSet
import com.nimbusds.jwt.SignedJWT
import java.time.Instant
import java.util.Date

/** 테스트용 액세스 토큰을 만들어요. 토큰 발급 API가 생기기 전까지 인증이 필요한 API 테스트에 써요. */
object TestTokens {
    /** src/test/resources/application-test.yml의 kkulevel.jwt.secret과 같아요 */
    const val SECRET = "test-only-jwt-secret-0123456789abcdef"

    fun create(
        subject: String? = "1",
        expiresAt: Instant? = Instant.now().plusSeconds(600),
        secret: String = SECRET,
    ): String {
        val claims =
            JWTClaimsSet
                .Builder()
                .apply {
                    subject?.let { subject(it) }
                    expiresAt?.let { expirationTime(Date.from(it)) }
                }.build()
        val jwt = SignedJWT(JWSHeader(JWSAlgorithm.HS256), claims)
        jwt.sign(MACSigner(secret.toByteArray(Charsets.UTF_8)))
        return jwt.serialize()
    }

    fun bearer(userId: Long = 1): String = "Bearer ${create(subject = userId.toString())}"
}
