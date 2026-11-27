package com.kkulevel.notify.service

import com.google.firebase.messaging.BatchResponse
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingException
import com.google.firebase.messaging.MessagingErrorCode
import com.google.firebase.messaging.MulticastMessage
import com.google.firebase.messaging.SendResponse
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`

class PushSenderTest {
    private val message = PushMessage(title = "결과가 나왔어요", body = "꾸밈 레벨을 확인해 보세요", data = mapOf("screen" to "result"))

    @Test
    fun `성공한 수와 무효 토큰을 돌려준다`() {
        val messaging =
            messagingReturning(
                batch(
                    success(),
                    failure(MessagingErrorCode.UNREGISTERED),
                    failure(MessagingErrorCode.UNAVAILABLE),
                    failure(MessagingErrorCode.SENDER_ID_MISMATCH),
                ),
            )

        val result = FcmPushSender(messaging).send(listOf("a", "b", "c", "d"), message)

        assertThat(result.sent).isEqualTo(1)
        // 일시적인 실패(UNAVAILABLE)는 무효로 보지 않아요
        assertThat(result.invalidTokens).containsExactly("b", "d")
    }

    @Test
    fun `INVALID_ARGUMENT는 무효 토큰으로 보지 않는다`() {
        val messaging = messagingReturning(batch(failure(MessagingErrorCode.INVALID_ARGUMENT)))

        assertThat(FcmPushSender(messaging).send(listOf("a"), message)).isEqualTo(PushResult.NONE)
    }

    @Test
    fun `토큰이 없으면 FCM을 부르지 않는다`() {
        val messaging = mock(FirebaseMessaging::class.java)

        assertThat(FcmPushSender(messaging).send(emptyList(), message)).isEqualTo(PushResult.NONE)
        verify(messaging, never()).sendEachForMulticast(any(MulticastMessage::class.java))
    }

    @Test
    fun `토큰이 500개를 넘으면 나눠 보내고 중복은 한 번만 보낸다`() {
        val tokens = (1..700).map { "t$it" } + "t1"
        val messaging =
            messagingReturning(
                batch(*Array(500) { success() }),
                batch(*Array(200) { success() }),
            )

        val result = FcmPushSender(messaging).send(tokens, message)

        assertThat(result.sent).isEqualTo(700)
        verify(messaging, times(2)).sendEachForMulticast(any(MulticastMessage::class.java))
    }

    @Test
    fun `요청 전체가 실패해도 예외를 던지지 않는다`() {
        // 스텁을 만드는 도중에 다른 mock을 만들면 Mockito가 실패해서 예외를 먼저 만들어요
        val failure = error(MessagingErrorCode.INTERNAL)
        val messaging = mock(FirebaseMessaging::class.java)
        `when`(messaging.sendEachForMulticast(any(MulticastMessage::class.java))).thenThrow(failure)

        assertThat(FcmPushSender(messaging).send(listOf("a"), message)).isEqualTo(PushResult.NONE)
    }

    @Test
    fun `키가 없을 때 쓰는 발송기는 보내지 않고 0을 돌려준다`() {
        assertThat(LoggingPushSender().send(listOf("a", "b"), message)).isEqualTo(PushResult.NONE)
    }

    private fun messagingReturning(
        first: BatchResponse,
        vararg rest: BatchResponse,
    ): FirebaseMessaging {
        val messaging = mock(FirebaseMessaging::class.java)
        `when`(messaging.sendEachForMulticast(any(MulticastMessage::class.java))).thenReturn(first, *rest)
        return messaging
    }

    private fun batch(vararg responses: SendResponse): BatchResponse {
        val batch = mock(BatchResponse::class.java)
        `when`(batch.responses).thenReturn(responses.toList())
        return batch
    }

    private fun success(): SendResponse {
        val response = mock(SendResponse::class.java)
        `when`(response.isSuccessful).thenReturn(true)
        return response
    }

    private fun failure(code: MessagingErrorCode): SendResponse {
        val response = mock(SendResponse::class.java)
        val error = error(code)
        `when`(response.isSuccessful).thenReturn(false)
        `when`(response.exception).thenReturn(error)
        return response
    }

    private fun error(code: MessagingErrorCode): FirebaseMessagingException {
        val error = mock(FirebaseMessagingException::class.java)
        `when`(error.messagingErrorCode).thenReturn(code)
        return error
    }
}
