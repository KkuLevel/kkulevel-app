package com.kkulevel.notify.dto

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class NotificationContentTest {
    @Test
    fun `입력 완료 알림은 제출 수와 약속 제목을 넣고 05로 보낸다`() {
        val content = NotificationContent.Submitted("토요일 성수 브런치", submittedCount = 2, totalCount = 3)

        assertThat(content.type.value).isEqualTo("submitted")
        assertThat(content.type.screen).isEqualTo("level_input")
        assertThat(content.title).isEqualTo("레벨 입력 2/3")
        assertThat(content.body).isEqualTo("'토요일 성수 브런치'에 누군가 레벨을 입력했어요")
    }

    @Test
    fun `결과 알림은 06으로, 피드백 요청은 07-B로 보낸다`() {
        assertThat(NotificationContent.Result("브런치").type.screen).isEqualTo("result")
        assertThat(NotificationContent.Result("브런치").actorUserId).isNull()
        assertThat(NotificationContent.FeedbackRequest("브런치").type.value).isEqualTo("feedback_request")
        assertThat(NotificationContent.FeedbackRequest("브런치").type.screen).isEqualTo("feedback")
    }

    @Test
    fun `친구 요청 알림은 보낸 사람 닉네임을 넣고 닉네임이 없으면 누군가로 보낸다`() {
        val content = NotificationContent.FriendRequest(requesterId = 11, requesterNickname = "지훈")

        assertThat(content.type.value).isEqualTo("friend_request")
        assertThat(content.type.screen).isEqualTo("friends")
        assertThat(content.actorUserId).isEqualTo(11)
        assertThat(content.title).isEqualTo("친구 요청")
        assertThat(content.body).isEqualTo("지훈님이 친구 요청을 보냈어요")
        assertThat(NotificationContent.FriendRequest(11, null).body).isEqualTo("누군가 친구 요청을 보냈어요")
        assertThat(NotificationContent.FriendRequest(11, " ").body).isEqualTo("누군가 친구 요청을 보냈어요")
    }
}
