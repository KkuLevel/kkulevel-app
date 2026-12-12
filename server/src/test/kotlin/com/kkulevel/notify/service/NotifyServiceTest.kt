package com.kkulevel.notify.service

import com.kkulevel.notify.domain.DevicePlatform
import com.kkulevel.notify.domain.NotificationRepository
import com.kkulevel.notify.domain.NotificationType
import com.kkulevel.notify.dto.NotificationContent
import com.kkulevel.notify.dto.UpdateNotificationSettingsRequest
import com.kkulevel.support.IntegrationTest
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate

/**
 * 실제 PostgreSQL과 트랜잭션으로 "커밋 뒤에 보낸다"를 확인해요.
 * 공통 컨텍스트를 바꾸지 않으려고 NotifyService는 가짜 발송기를 넣어 직접 만들어요.
 */
@IntegrationTest
class NotifyServiceTest(
    @Autowired private val notificationRepository: NotificationRepository,
    @Autowired private val deviceTokenService: DeviceTokenService,
    @Autowired private val notificationSettingService: NotificationSettingService,
    @Autowired private val transactionManager: PlatformTransactionManager,
    @Autowired private val jdbcTemplate: JdbcTemplate,
) {
    private val pushSender = RecordingPushSender()
    private val notifyService =
        NotifyService(notificationRepository, deviceTokenService, notificationSettingService, pushSender, transactionManager)
    private val transaction = TransactionTemplate(transactionManager)
    private val result = NotificationContent.Result(appointmentTitle = "토요일 성수 브런치")
    private val feedbackRequest = NotificationContent.FeedbackRequest(appointmentTitle = "토요일 성수 브런치")
    private val friendRequest = NotificationContent.FriendRequest(requesterId = OTHER_USER, requesterNickname = "지훈")

    @AfterEach
    fun cleanUp() {
        jdbcTemplate.update("DELETE FROM notifications")
        jdbcTemplate.update("DELETE FROM device_tokens")
        jdbcTemplate.update("DELETE FROM notification_settings")
    }

    @Test
    fun `트랜잭션 안에서 부르면 기록은 바로 남기고 푸시는 커밋 뒤에 보낸다`() {
        deviceTokenService.register(USER, "token-1", DevicePlatform.ANDROID)
        deviceTokenService.register(OTHER_USER, "token-2", DevicePlatform.IOS)

        transaction.executeWithoutResult {
            notifyService.send(listOf(USER, OTHER_USER), APPOINTMENT, result)
            assertThat(pushSender.calls).isEmpty()
        }

        assertThat(pushSender.calls).hasSize(1)
        val (tokens, message) = pushSender.calls.single()
        assertThat(tokens).containsExactlyInAnyOrder("token-1", "token-2")
        assertThat(message.title).isEqualTo("결과가 나왔어요")
        assertThat(message.body).isEqualTo("'토요일 성수 브런치' 꾸밈 레벨을 확인해 보세요")
        assertThat(message.data).isEqualTo(mapOf("type" to "result", "appointment_id" to "7", "screen" to "result"))
        assertThat(rows()).containsExactlyInAnyOrder(
            Row(USER, "result", APPOINTMENT, "결과가 나왔어요"),
            Row(OTHER_USER, "result", APPOINTMENT, "결과가 나왔어요"),
        )
    }

    @Test
    fun `호출한 쪽이 롤백되면 기록도 푸시도 남지 않는다`() {
        deviceTokenService.register(USER, "token-1", DevicePlatform.ANDROID)

        transaction.executeWithoutResult { status ->
            notifyService.send(listOf(USER), APPOINTMENT, result)
            status.setRollbackOnly()
        }

        assertThat(rows()).isEmpty()
        assertThat(pushSender.calls).isEmpty()
    }

    @Test
    fun `트랜잭션 없이 부르면 바로 저장하고 보낸다`() {
        deviceTokenService.register(USER, "token-1", DevicePlatform.ANDROID)

        notifyService.send(listOf(USER), APPOINTMENT, NotificationContent.FeedbackRequest("토요일 성수 브런치"))

        assertThat(rows()).containsExactly(Row(USER, "feedback_request", APPOINTMENT, "어제 약속은 어땠어요?"))
        assertThat(
            pushSender.calls
                .single()
                .second.data["screen"],
        ).isEqualTo("feedback")
    }

    @Test
    fun `발송이 예외를 던져도 send와 호출한 쪽의 커밋은 성공한다`() {
        deviceTokenService.register(USER, "token-1", DevicePlatform.ANDROID)
        pushSender.failWith = IllegalStateException("FCM down")

        transaction.executeWithoutResult { notifyService.send(listOf(USER), APPOINTMENT, result) }

        assertThat(rows()).hasSize(1)
    }

    @Test
    fun `FCM이 무효라고 알려 준 토큰은 커밋 뒤에 지운다`() {
        deviceTokenService.register(USER, "token-1", DevicePlatform.ANDROID)
        deviceTokenService.register(OTHER_USER, "token-2", DevicePlatform.ANDROID)
        pushSender.invalidTokens = listOf("token-2")

        transaction.executeWithoutResult { notifyService.send(listOf(USER, OTHER_USER), APPOINTMENT, result) }

        assertThat(deviceTokenService.findTokens(listOf(USER, OTHER_USER))).containsExactly("token-1")
    }

    @Test
    fun `토큰이 없는 사용자도 기록은 남기고 같은 사용자가 겹치면 한 번만 남긴다`() {
        notifyService.send(listOf(USER, USER), APPOINTMENT, result)

        assertThat(rows()).hasSize(1)
        assertThat(pushSender.calls.single().first).isEmpty()
    }

    @Test
    fun `받는 사람이 없으면 아무것도 하지 않는다`() {
        notifyService.send(emptyList(), APPOINTMENT, result)

        assertThat(rows()).isEmpty()
        assertThat(pushSender.calls).isEmpty()
    }

    @Test
    fun `이미 보낸 약속 id만 돌려준다`() {
        notifyService.send(listOf(USER), APPOINTMENT, feedbackRequest)
        notifyService.send(listOf(USER), ANOTHER_APPOINTMENT, feedbackRequest)

        val sent =
            notifyService.findSentAppointmentIds(
                listOf(APPOINTMENT, ANOTHER_APPOINTMENT, NOT_SENT_APPOINTMENT),
                NotificationType.FEEDBACK_REQUEST,
            )

        assertThat(sent).containsExactlyInAnyOrder(APPOINTMENT, ANOTHER_APPOINTMENT)
    }

    @Test
    fun `다른 종류로 보낸 기록은 보낸 것으로 치지 않는다`() {
        notifyService.send(listOf(USER), APPOINTMENT, result)

        val sent = notifyService.findSentAppointmentIds(listOf(APPOINTMENT), NotificationType.FEEDBACK_REQUEST)

        assertThat(sent).isEmpty()
    }

    @Test
    fun `같은 약속에 여러 사람 기록이 있어도 약속 id는 한 번만 나온다`() {
        notifyService.send(listOf(USER, OTHER_USER), APPOINTMENT, feedbackRequest)

        assertThat(
            notificationRepository.findSentAppointmentIds(listOf(APPOINTMENT), NotificationType.FEEDBACK_REQUEST),
        ).containsExactly(APPOINTMENT)
        assertThat(
            notifyService.findSentAppointmentIds(listOf(APPOINTMENT), NotificationType.FEEDBACK_REQUEST),
        ).containsExactly(APPOINTMENT)
    }

    @Test
    fun `약속 id가 비어 있으면 빈 결과를 돌려준다`() {
        notifyService.send(listOf(USER), APPOINTMENT, feedbackRequest)

        assertThat(notifyService.findSentAppointmentIds(emptyList(), NotificationType.FEEDBACK_REQUEST)).isEmpty()
    }

    @Test
    fun `결과 푸시를 끈 사용자에게는 결과 푸시를 보내지 않고 다시 켜면 보낸다`() {
        deviceTokenService.register(USER, "token-1", DevicePlatform.ANDROID)
        notificationSettingService.update(USER, UpdateNotificationSettingsRequest(result = false))

        transaction.executeWithoutResult { notifyService.send(listOf(USER), APPOINTMENT, result) }

        assertThat(pushSender.calls).isEmpty()
        // 푸시만 빼고 기록은 남아서 11 목록에 보여요
        assertThat(rows()).containsExactly(Row(USER, "result", APPOINTMENT, "결과가 나왔어요"))

        notificationSettingService.update(USER, UpdateNotificationSettingsRequest(result = true))
        transaction.executeWithoutResult { notifyService.send(listOf(USER), ANOTHER_APPOINTMENT, result) }

        assertThat(pushSender.calls.single().first).containsExactly("token-1")
    }

    @Test
    fun `끈 사용자만 빼고 나머지에게는 보낸다`() {
        deviceTokenService.register(USER, "token-1", DevicePlatform.ANDROID)
        deviceTokenService.register(OTHER_USER, "token-2", DevicePlatform.IOS)
        notificationSettingService.update(OTHER_USER, UpdateNotificationSettingsRequest(result = false))

        notifyService.send(listOf(USER, OTHER_USER), APPOINTMENT, result)

        assertThat(pushSender.calls.single().first).containsExactly("token-1")
        assertThat(rows()).hasSize(2)
    }

    @Test
    fun `다른 종류를 끈 것은 이 종류의 발송에 영향을 주지 않는다`() {
        deviceTokenService.register(USER, "token-1", DevicePlatform.ANDROID)
        notificationSettingService.update(USER, UpdateNotificationSettingsRequest(submitted = false, feedbackRequest = false))

        notifyService.send(listOf(USER), APPOINTMENT, result)

        assertThat(pushSender.calls.single().first).containsExactly("token-1")
    }

    @Test
    fun `약속이 없는 친구 요청 알림은 appointment_id 없이 기록하고 푸시 data에서도 뺀다`() {
        deviceTokenService.register(USER, "token-1", DevicePlatform.ANDROID)

        transaction.executeWithoutResult { notifyService.send(listOf(USER), null, friendRequest) }

        assertThat(rows()).containsExactly(Row(USER, "friend_request", null, "친구 요청"))
        val (tokens, message) = pushSender.calls.single()
        assertThat(tokens).containsExactly("token-1")
        assertThat(message.body).isEqualTo("지훈님이 친구 요청을 보냈어요")
        assertThat(message.data).isEqualTo(mapOf("type" to "friend_request", "screen" to "friends"))
    }

    @Test
    fun `친구 요청 푸시를 끈 사용자에게는 기록만 남기고 푸시를 보내지 않는다`() {
        deviceTokenService.register(USER, "token-1", DevicePlatform.ANDROID)
        notificationSettingService.update(USER, UpdateNotificationSettingsRequest(friendRequest = false))

        transaction.executeWithoutResult { notifyService.send(listOf(USER), null, friendRequest) }

        assertThat(pushSender.calls).isEmpty()
        assertThat(rows()).containsExactly(Row(USER, "friend_request", null, "친구 요청"))

        // 친구 요청을 끈 것은 약속 알림에 영향을 주지 않아요
        notifyService.send(listOf(USER), APPOINTMENT, result)
        assertThat(pushSender.calls.single().first).containsExactly("token-1")
    }

    @Test
    fun `같은 사람이 24시간 안에 다시 보낸 친구 요청 알림은 기록도 푸시도 만들지 않는다`() {
        deviceTokenService.register(USER, "token-1", DevicePlatform.ANDROID)
        notifyService.send(listOf(USER), null, friendRequest)

        transaction.executeWithoutResult { notifyService.send(listOf(USER), null, friendRequest) }

        assertThat(rows()).hasSize(1)
        assertThat(pushSender.calls).hasSize(1)
    }

    @Test
    fun `24시간이 지났거나 다른 사람이 보낸 친구 요청 알림은 다시 남긴다`() {
        notifyService.send(listOf(USER), null, friendRequest)
        jdbcTemplate.update("UPDATE notifications SET created_at = now() - interval '25 hours'")

        notifyService.send(listOf(USER), null, friendRequest)
        notifyService.send(listOf(USER), null, NotificationContent.FriendRequest(requesterId = ANOTHER_USER, requesterNickname = "민지"))
        // 같은 사람의 요청이어도 아직 받지 않은 사람에게는 남겨요
        notifyService.send(listOf(USER, ANOTHER_USER), null, friendRequest)

        assertThat(rows().map { it.userId }).containsExactlyInAnyOrder(USER, USER, USER, ANOTHER_USER)
        assertThat(
            jdbcTemplate.queryForList("SELECT actor_user_id FROM notifications WHERE user_id = ?", Long::class.java, USER),
        ).containsExactlyInAnyOrder(OTHER_USER, OTHER_USER, ANOTHER_USER)
    }

    @Test
    fun `약속 알림은 같은 내용을 다시 보내도 거르지 않는다`() {
        notifyService.send(listOf(USER), APPOINTMENT, result)
        notifyService.send(listOf(USER), APPOINTMENT, result)

        assertThat(rows()).hasSize(2)
        assertThat(jdbcTemplate.queryForList("SELECT actor_user_id FROM notifications", Long::class.java)).containsOnlyNulls()
    }

    @Test
    fun `친구 요청에만 약속 id가 없어야 하고 어긋나면 저장 전에 실패한다`() {
        assertThatThrownBy { notifyService.send(listOf(USER), null, result) }.isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { notifyService.send(listOf(USER), APPOINTMENT, friendRequest) }
            .isInstanceOf(IllegalArgumentException::class.java)

        assertThat(rows()).isEmpty()
        assertThat(pushSender.calls).isEmpty()
    }

    private fun rows(): List<Row> =
        jdbcTemplate.query("SELECT user_id, type, appointment_id, title FROM notifications") { rs, _ ->
            Row(
                rs.getLong("user_id"),
                rs.getString("type"),
                (rs.getObject("appointment_id") as Number?)?.toLong(),
                rs.getString("title"),
            )
        }

    private data class Row(
        val userId: Long,
        val type: String,
        val appointmentId: Long?,
        val title: String,
    )

    /** 보낸 내용을 기록만 하는 발송기. [invalidTokens]와 [failWith]로 FCM 응답을 흉내 내요 */
    private class RecordingPushSender : PushSender {
        val calls = mutableListOf<Pair<List<String>, PushMessage>>()
        var invalidTokens: List<String> = emptyList()
        var failWith: RuntimeException? = null

        override fun send(
            tokens: List<String>,
            message: PushMessage,
        ): PushResult {
            calls += tokens to message
            failWith?.let { throw it }
            return PushResult(sent = tokens.size - invalidTokens.size, invalidTokens = invalidTokens)
        }
    }

    companion object {
        private const val USER = 1L
        private const val OTHER_USER = 2L
        private const val ANOTHER_USER = 3L
        private const val APPOINTMENT = 7L
        private const val ANOTHER_APPOINTMENT = 8L
        private const val NOT_SENT_APPOINTMENT = 9L
    }
}
