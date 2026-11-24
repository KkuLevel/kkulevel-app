package com.kkulevel.notify.service

import com.google.auth.oauth2.GoogleCredentials
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.kkulevel.common.config.KkulevelProperties
import org.slf4j.LoggerFactory
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import java.nio.file.Files
import java.nio.file.Path

/**
 * `FCM_CREDENTIALS_PATH`에 서비스 계정 키 파일이 있으면 FCM으로 보내고, 없으면 로그만 남기는 발송기를 써요.
 * 키 파일은 repo에 올리지 않아요 (`server/secrets/`는 gitignore). 파일이 있는데 내용이 잘못됐으면 앱이 뜨지 않아요.
 */
@Configuration
class PushSenderConfiguration {
    private val log = LoggerFactory.getLogger(javaClass)

    @Bean
    fun pushSender(properties: KkulevelProperties): PushSender {
        val path = Path.of(properties.fcm.credentialsPath)
        if (!Files.isRegularFile(path)) {
            // 로컬과 테스트에서는 정상이에요. 배포 서버에서 이 로그가 보이면 키 파일 위치를 확인해요
            log.warn("FCM credentials not found at {}; push notifications are disabled", path.toAbsolutePath())
            return LoggingPushSender()
        }
        val app =
            FirebaseApp.getApps().firstOrNull { it.name == APP_NAME }
                ?: Files.newInputStream(path).use { input ->
                    val options = FirebaseOptions.builder().setCredentials(GoogleCredentials.fromStream(input)).build()
                    FirebaseApp.initializeApp(options, APP_NAME)
                }
        log.info("FCM push sender is enabled")
        return FcmPushSender(FirebaseMessaging.getInstance(app))
    }

    companion object {
        private const val APP_NAME = "kkulevel"
    }
}
