package com.kkulevel.notify.service

import com.kkulevel.common.config.KkulevelProperties
import com.kkulevel.support.IntegrationTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Qualifier
import java.nio.file.Files
import java.nio.file.Path
import java.security.KeyPairGenerator
import java.time.Duration
import java.util.Base64

@IntegrationTest
class PushSenderConfigurationTest(
    // 다른 API 테스트용 기록 발송기(TestPushes)가 @Primary라서, 설정 클래스가 만든 빈을 이름으로 받아요
    @Autowired @Qualifier("pushSender") private val pushSender: PushSender,
) {
    @Test
    fun `서비스 계정 키 파일이 없으면 로그만 남기는 발송기를 쓴다`() {
        // application-test.yml의 kkulevel.fcm.credentials-path는 없는 파일이에요
        assertThat(pushSender).isInstanceOf(LoggingPushSender::class.java)
    }

    @Test
    fun `서비스 계정 키 파일이 있으면 FCM 발송기를 쓴다`(
        @TempDir dir: Path,
    ) {
        // 네트워크 없이 형식만 맞춘 가짜 키예요. 실제로 보내지는 않아요
        val keyFile = dir.resolve("fcm-service-account.json")
        Files.writeString(keyFile, fakeServiceAccountJson())

        val sender = PushSenderConfiguration().pushSender(properties(keyFile))

        assertThat(sender).isInstanceOf(FcmPushSender::class.java)
    }

    private fun properties(keyFile: Path) =
        KkulevelProperties(
            session = KkulevelProperties.Session(absoluteTimeout = Duration.ofDays(30)),
            fcm = KkulevelProperties.Fcm(credentialsPath = keyFile.toString()),
            photo = KkulevelProperties.Photo(dir = "build/test-photos"),
        )

    private fun fakeServiceAccountJson(): String {
        val key =
            KeyPairGenerator
                .getInstance("RSA")
                .apply { initialize(2048) }
                .generateKeyPair()
                .private
        val pem =
            "-----BEGIN PRIVATE KEY-----\n" +
                Base64.getMimeEncoder(64, "\n".toByteArray()).encodeToString(key.encoded) +
                "\n-----END PRIVATE KEY-----\n"
        return """
            {
              "type": "service_account",
              "project_id": "kkulevel-test",
              "private_key_id": "test",
              "private_key": "${pem.replace("\n", "\\n")}",
              "client_email": "test@kkulevel-test.iam.gserviceaccount.com",
              "client_id": "1",
              "token_uri": "https://oauth2.googleapis.com/token"
            }
            """.trimIndent()
    }
}
