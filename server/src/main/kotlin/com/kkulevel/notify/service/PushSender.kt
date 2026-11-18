package com.kkulevel.notify.service

import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingException
import com.google.firebase.messaging.MessagingErrorCode
import com.google.firebase.messaging.MulticastMessage
import com.google.firebase.messaging.Notification
import org.slf4j.LoggerFactory

/** 푸시 한 건의 내용이에요. `data`는 앱이 탭했을 때 이동할 화면 정보예요 (값은 문자열만 돼요). */
data class PushMessage(
    val title: String,
    val body: String,
    val data: Map<String, String> = emptyMap(),
)

/** [invalidTokens]는 앱이 지워졌거나 만료된 토큰이에요. 호출하는 쪽이 `DeviceTokenService.removeInvalid`로 지워요. */
data class PushResult(
    val sent: Int,
    val invalidTokens: List<String>,
) {
    companion object {
        val NONE = PushResult(sent = 0, invalidTokens = emptyList())
    }
}

/**
 * 토큰 목록으로 푸시를 보내요. **예외를 던지지 않아요.** 실패는 [PushResult]와 로그로만 알려요 (#16 제안).
 * 서비스 계정 키가 없으면 [LoggingPushSender]가 대신 들어가서 테스트와 로컬 실행은 Firebase 없이 돌아요.
 */
interface PushSender {
    fun send(
        tokens: List<String>,
        message: PushMessage,
    ): PushResult
}

/** Firebase Admin SDK로 보내요. FCM은 한 번에 토큰 500개까지 받아서 나눠 보내요. */
class FcmPushSender(
    private val messaging: FirebaseMessaging,
) : PushSender {
    private val log = LoggerFactory.getLogger(javaClass)

    override fun send(
        tokens: List<String>,
        message: PushMessage,
    ): PushResult {
        val distinct = tokens.distinct()
        if (distinct.isEmpty()) return PushResult.NONE

        var sent = 0
        val invalid = mutableListOf<String>()
        distinct.chunked(MAX_TOKENS_PER_REQUEST).forEach { chunk ->
            try {
                val response = messaging.sendEachForMulticast(build(chunk, message))
                response.responses.forEachIndexed { i, result ->
                    when {
                        result.isSuccessful -> sent++
                        isInvalidToken(result.exception) -> invalid += chunk[i]
                        else -> log.warn("FCM send failed: {}", result.exception?.messagingErrorCode)
                    }
                }
            } catch (e: FirebaseMessagingException) {
                // 요청 전체가 실패 (인증 오류, 네트워크 등). 토큰 문제가 아니라서 무효로 보지 않아요
                log.error("FCM request failed for {} tokens: {}", chunk.size, e.messagingErrorCode, e)
            }
        }
        return PushResult(sent = sent, invalidTokens = invalid)
    }

    private fun build(
        tokens: List<String>,
        message: PushMessage,
    ): MulticastMessage =
        MulticastMessage
            .builder()
            .addAllTokens(tokens)
            .setNotification(
                Notification
                    .builder()
                    .setTitle(message.title)
                    .setBody(message.body)
                    .build(),
            ).putAllData(message.data)
            .build()

    /**
     * 이 토큰으로는 다시 보내도 안 되는 경우예요. `INVALID_ARGUMENT`는 메시지 내용이 잘못됐을 때도 나와서 넣지 않았어요.
     * 넣으면 메시지 하나가 잘못됐을 때 모든 토큰이 지워져요.
     */
    private fun isInvalidToken(e: FirebaseMessagingException?): Boolean =
        e?.messagingErrorCode == MessagingErrorCode.UNREGISTERED ||
            e?.messagingErrorCode == MessagingErrorCode.SENDER_ID_MISMATCH

    companion object {
        const val MAX_TOKENS_PER_REQUEST = 500
    }
}

/** 서비스 계정 키가 없을 때 쓰는 발송기예요. 실제로 보내지 않고 로그만 남겨요. 토큰과 내용은 로그에 남기지 않아요. */
class LoggingPushSender : PushSender {
    private val log = LoggerFactory.getLogger(javaClass)

    override fun send(
        tokens: List<String>,
        message: PushMessage,
    ): PushResult {
        log.info("FCM is not configured; skipped a push to {} tokens", tokens.distinct().size)
        return PushResult.NONE
    }
}
