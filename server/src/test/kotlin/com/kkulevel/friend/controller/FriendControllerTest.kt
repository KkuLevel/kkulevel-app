package com.kkulevel.friend.controller

import com.jayway.jsonpath.JsonPath
import com.kkulevel.support.IntegrationTest
import com.kkulevel.support.TestPushes
import com.kkulevel.support.TestTokens
import org.assertj.core.api.Assertions.assertThat
import org.hamcrest.Matchers.matchesPattern
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

@IntegrationTest
class FriendControllerTest(
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val jdbcTemplate: JdbcTemplate,
) {
    @BeforeEach
    fun clearPushes() {
        TestPushes.calls.clear()
    }

    @AfterEach
    fun cleanUp() {
        jdbcTemplate.update("DELETE FROM friendships")
        jdbcTemplate.update("DELETE FROM notifications WHERE type = 'friend_request'")
        jdbcTemplate.update("DELETE FROM device_tokens WHERE token LIKE 'friend-test-%'")
        jdbcTemplate.update(
            "DELETE FROM appointment_participants WHERE appointment_id IN (SELECT id FROM appointments WHERE invite_code LIKE 'FR%')",
        )
        jdbcTemplate.update("DELETE FROM appointments WHERE invite_code LIKE 'FR%'")
        jdbcTemplate.update("UPDATE users SET friend_code = NULL, deleted_at = NULL WHERE id BETWEEN ? AND ?", A, D)
    }

    // 친구 코드

    @Test
    fun `내 친구 코드는 처음 조회할 때 만들고 다시 조회해도 같다`() {
        val first = friendCode(A)

        mockMvc.get("/users/me/friend-code") { header("Authorization", TestTokens.bearer(A)) }.andExpect {
            status { isOk() }
            jsonPath("$.friend_code") { value(first) }
        }
        mockMvc.get("/users/me/friend-code") { header("Authorization", TestTokens.bearer(B)) }.andExpect {
            jsonPath("$.friend_code") { value(matchesPattern("[A-HJ-NP-Z2-9]{8}")) }
        }
    }

    // 요청과 수락

    @Test
    fun `A가 B의 코드로 요청하고 B가 수락하면 두 사람의 목록에 서로 보인다`() {
        addFriend(A, friendCode(B).lowercase()).andExpect {
            status { isCreated() }
            jsonPath("$.status") { value("pending") }
        }
        // 수락하기 전에는 친구 목록에 없고 B의 받은 요청에만 있다
        friends(A).andExpect { jsonPath("$.items.length()") { value(0) } }
        mockMvc.get("/friends/requests") { header("Authorization", TestTokens.bearer(A)) }.andExpect {
            jsonPath("$.items.length()") { value(0) }
        }
        val requestId =
            requests(B)
                .andExpect {
                    status { isOk() }
                    jsonPath("$.items.length()") { value(1) }
                    jsonPath("$.items[0].request_id") { isNumber() }
                    jsonPath("$.items[0].user_id") { value(A) }
                    jsonPath("$.items[0].nickname") { value("테스트$A") }
                    jsonPath("$.items[0].created_at") { value(matchesPattern(".+\\+09:00")) }
                }.readLong("$.items[0].request_id")

        post(B, "/friends/requests/$requestId/accept").andExpect { status { isNoContent() } }

        friends(A).andExpect {
            jsonPath("$.items.length()") { value(1) }
            jsonPath("$.items[0].user_id") { value(B) }
            jsonPath("$.items[0].nickname") { value("테스트$B") }
            jsonPath("$.items[0].appointment_count") { value(0) }
        }
        friends(B).andExpect {
            jsonPath("$.items.length()") { value(1) }
            jsonPath("$.items[0].user_id") { value(A) }
        }
        requests(B).andExpect { jsonPath("$.items.length()") { value(0) } }
    }

    @Test
    fun `받은 요청은 최근 요청이 먼저다`() {
        val code = friendCode(C)
        addFriend(A, code)
        addFriend(B, code)

        requests(C).andExpect {
            jsonPath("$.items[0].user_id") { value(B) }
            jsonPath("$.items[1].user_id") { value(A) }
        }
    }

    @Test
    fun `상대가 먼저 보낸 요청이 있으면 내 요청으로 바로 친구가 된다`() {
        addFriend(A, friendCode(B))

        addFriend(B, friendCode(A)).andExpect {
            status { isOk() }
            jsonPath("$.status") { value("accepted") }
        }
        friends(A).andExpect { jsonPath("$.items[0].user_id") { value(B) } }
        requests(B).andExpect { jsonPath("$.items.length()") { value(0) } }
    }

    // 친구 요청 알림

    @Test
    fun `요청하면 받는 사람의 알림 목록에 약속 없는 친구 요청 알림이 생긴다`() {
        addFriend(A, friendCode(B)).andExpect { status { isCreated() } }

        notifications(B).andExpect {
            jsonPath("$.items.length()") { value(1) }
            jsonPath("$.items[0].type") { value("friend_request") }
            jsonPath("$.items[0].appointment_id") { value(null) }
            jsonPath("$.items[0].title") { value("친구 요청") }
            jsonPath("$.items[0].body") { value("테스트${A}님이 친구 요청을 보냈어요") }
            jsonPath("$.items[0].read_at") { value(null) }
        }
        // 보낸 사람에게는 알림이 없다
        notifications(A).andExpect { jsonPath("$.items.length()") { value(0) } }
    }

    @Test
    fun `요청하면 커밋 뒤에 받는 사람의 기기로만 친구 요청 푸시가 나간다`() {
        registerDevice(A, "friend-test-a")
        registerDevice(B, "friend-test-b")

        addFriend(A, friendCode(B)).andExpect { status { isCreated() } }

        val (tokens, message) = TestPushes.calls.single()
        assertThat(tokens).containsExactly("friend-test-b")
        assertThat(message.title).isEqualTo("친구 요청")
        assertThat(message.body).isEqualTo("테스트${A}님이 친구 요청을 보냈어요")
        assertThat(message.data).isEqualTo(mapOf("type" to "friend_request", "screen" to "friends"))
    }

    @Test
    fun `요청을 취소하고 다시 요청해도 24시간 안에는 알림과 푸시가 한 번만 나간다`() {
        registerDevice(B, "friend-test-b")
        addFriend(A, friendCode(B))
        repeat(2) {
            delete(A, "/friends/requests/${sent(A).readLong("$.items[0].request_id")}").andExpect { status { isNoContent() } }
            addFriend(A, friendCode(B)).andExpect { status { isCreated() } }
        }

        notifications(B).andExpect { jsonPath("$.items.length()") { value(1) } }
        assertThat(TestPushes.calls).hasSize(1)
        // 다른 사람의 요청은 따로 알려요
        addFriend(C, friendCode(B)).andExpect { status { isCreated() } }
        notifications(B).andExpect { jsonPath("$.items.length()") { value(2) } }
    }

    @Test
    fun `거절당하고 다시 요청해도 24시간 안에는 알림이 한 번만 남는다`() {
        addFriend(A, friendCode(B))
        post(B, "/friends/requests/${requests(B).readLong("$.items[0].request_id")}/decline").andExpect { status { isNoContent() } }

        addFriend(A, friendCode(B)).andExpect { status { isCreated() } }

        requests(B).andExpect { jsonPath("$.items.length()") { value(1) } }
        notifications(B).andExpect { jsonPath("$.items.length()") { value(1) } }
    }

    @Test
    fun `차단 중에는 어느 쪽이 요청해도 알림이 남지 않는다`() {
        addFriend(A, friendCode(B))
        post(B, "/friends/$A/block").andExpect { status { isNoContent() } }
        jdbcTemplate.update("DELETE FROM notifications WHERE type = 'friend_request'")
        TestPushes.calls.clear()

        // 차단당한 A와 차단한 B 모두 404
        addFriend(A, friendCode(B)).andExpect { jsonPath("$.error.code") { value("FRIEND_CODE_NOT_FOUND") } }
        addFriend(B, friendCode(A)).andExpect { jsonPath("$.error.code") { value("FRIEND_CODE_NOT_FOUND") } }

        notifications(A).andExpect { jsonPath("$.items.length()") { value(0) } }
        notifications(B).andExpect { jsonPath("$.items.length()") { value(0) } }
        assertThat(TestPushes.calls).isEmpty()
    }

    @Test
    fun `요청한 사람이 탈퇴하면 받은 사람의 친구 요청 알림도 지워진다`() {
        val leaver = newUser()
        addFriend(leaver, friendCode(B)).andExpect { status { isCreated() } }
        addFriend(C, friendCode(B)).andExpect { status { isCreated() } }
        addFriend(A, friendCode(leaver)).andExpect { status { isCreated() } }

        delete(leaver, "/users/me").andExpect { status { isNoContent() } }

        notifications(B).andExpect {
            jsonPath("$.items.length()") { value(1) }
            jsonPath("$.items[0].body") { value("테스트${C}님이 친구 요청을 보냈어요") }
        }
        // 탈퇴한 사람이 받은 알림은 그대로 둬요 (internal-api §9)
        assertThat(
            jdbcTemplate.queryForObject("SELECT count(*) FROM notifications WHERE user_id = ?", Long::class.java, leaver),
        ).isEqualTo(1)
    }

    @Test
    fun `상대가 먼저 보낸 요청이 있어 바로 친구가 되면 알림을 보내지 않는다`() {
        addFriend(A, friendCode(B))

        addFriend(B, friendCode(A)).andExpect { jsonPath("$.status") { value("accepted") } }

        notifications(A).andExpect { jsonPath("$.items.length()") { value(0) } }
        notifications(B).andExpect { jsonPath("$.items.length()") { value(1) } }
        assertThat(TestPushes.calls).hasSize(1)
    }

    @Test
    fun `요청이 실패하면 알림을 남기지 않는다`() {
        addFriend(A, friendCode(B))

        addFriend(A, friendCode(B)).andExpect { jsonPath("$.error.code") { value("FRIEND_REQUEST_EXISTS") } }

        notifications(B).andExpect { jsonPath("$.items.length()") { value(1) } }
    }

    @Test
    fun `닉네임을 정하기 전인 사람이 요청하면 누군가로 알린다`() {
        val nameless = newUser()
        jdbcTemplate.update("UPDATE users SET nickname = NULL WHERE id = ?", nameless)

        addFriend(nameless, friendCode(B)).andExpect { status { isCreated() } }

        notifications(B).andExpect { jsonPath("$.items[0].body") { value("누군가 친구 요청을 보냈어요") } }
    }

    @Test
    fun `거절하면 요청이 사라지고 다시 요청할 수 있다`() {
        addFriend(A, friendCode(B))
        val requestId = requests(B).readLong("$.items[0].request_id")

        post(B, "/friends/requests/$requestId/decline").andExpect { status { isNoContent() } }

        requests(B).andExpect { jsonPath("$.items.length()") { value(0) } }
        friends(A).andExpect { jsonPath("$.items.length()") { value(0) } }
        addFriend(A, friendCode(B)).andExpect { status { isCreated() } }
    }

    @Test
    fun `받은 사람이 아니면 수락과 거절이 404다`() {
        addFriend(A, friendCode(B))
        val requestId = requests(B).readLong("$.items[0].request_id")

        for (user in listOf(A, C)) {
            for (action in listOf("accept", "decline")) {
                post(user, "/friends/requests/$requestId/$action").andExpect {
                    status { isNotFound() }
                    jsonPath("$.error.code") { value("FRIEND_REQUEST_NOT_FOUND") }
                }
            }
        }
        post(B, "/friends/requests/999999/accept").andExpect { jsonPath("$.error.code") { value("FRIEND_REQUEST_NOT_FOUND") } }
        requests(B).andExpect { jsonPath("$.items.length()") { value(1) } }
    }

    // 보낸 요청과 취소

    @Test
    fun `보낸 요청은 받는 사람으로 최근 요청이 먼저고 받는 사람이 탈퇴하면 빠진다`() {
        addFriend(A, friendCode(B))
        addFriend(A, friendCode(C))
        addFriend(A, friendCode(D))
        jdbcTemplate.update("UPDATE users SET deleted_at = now() WHERE id = ?", D)

        sent(A).andExpect {
            status { isOk() }
            jsonPath("$.items.length()") { value(2) }
            jsonPath("$.items[0].request_id") { isNumber() }
            jsonPath("$.items[0].user_id") { value(C) }
            jsonPath("$.items[0].nickname") { value("테스트$C") }
            jsonPath("$.items[0].created_at") { value(matchesPattern(".+\\+09:00")) }
            jsonPath("$.items[1].user_id") { value(B) }
        }
        // 받은 요청은 보낸 요청 목록에 없다
        sent(B).andExpect { jsonPath("$.items.length()") { value(0) } }
    }

    @Test
    fun `보낸 요청을 취소하면 받은 사람의 목록에서 사라지고 다시 요청할 수 있다`() {
        addFriend(A, friendCode(B))
        val requestId = sent(A).readLong("$.items[0].request_id")
        assertThat(requests(B).readLong("$.items[0].request_id")).isEqualTo(requestId)

        delete(A, "/friends/requests/$requestId").andExpect { status { isNoContent() } }

        sent(A).andExpect { jsonPath("$.items.length()") { value(0) } }
        requests(B).andExpect { jsonPath("$.items.length()") { value(0) } }
        post(B, "/friends/requests/$requestId/accept").andExpect { jsonPath("$.error.code") { value("FRIEND_REQUEST_NOT_FOUND") } }
        addFriend(A, friendCode(B)).andExpect { status { isCreated() } }
    }

    @Test
    fun `남의 요청이나 없는 요청은 취소할 수 없다`() {
        addFriend(A, friendCode(B))
        val requestId = sent(A).readLong("$.items[0].request_id")

        // 받은 사람과 관계없는 사람 모두 404이고 요청은 그대로다
        for (user in listOf(B, C)) {
            delete(user, "/friends/requests/$requestId").andExpect {
                status { isNotFound() }
                jsonPath("$.error.code") { value("FRIEND_REQUEST_NOT_FOUND") }
            }
        }
        delete(A, "/friends/requests/999999").andExpect {
            status { isNotFound() }
            jsonPath("$.error.code") { value("FRIEND_REQUEST_NOT_FOUND") }
        }
        requests(B).andExpect { jsonPath("$.items.length()") { value(1) } }
    }

    @Test
    fun `수락했거나 거절했거나 차단된 요청은 취소할 수 없다`() {
        addFriend(A, friendCode(B))
        val accepted = sent(A).readLong("$.items[0].request_id")
        post(B, "/friends/requests/$accepted/accept")
        addFriend(A, friendCode(C))
        val declined = sent(A).readLong("$.items[0].request_id")
        post(C, "/friends/requests/$declined/decline")
        addFriend(A, friendCode(D))
        val blocked = sent(A).readLong("$.items[0].request_id")
        post(D, "/friends/$A/block")

        for (id in listOf(accepted, declined, blocked)) {
            delete(A, "/friends/requests/$id").andExpect {
                status { isNotFound() }
                jsonPath("$.error.code") { value("FRIEND_REQUEST_NOT_FOUND") }
            }
        }
        // 친구 관계와 차단은 그대로다
        friends(A).andExpect { jsonPath("$.items[0].user_id") { value(B) } }
        blocks(D).andExpect { jsonPath("$.items[0].user_id") { value(A) } }
    }

    // 요청 오류

    @Test
    fun `없는 코드는 404이고 내 코드는 400이다`() {
        addFriend(A, "NOPE2345").andExpect {
            status { isNotFound() }
            jsonPath("$.error.code") { value("FRIEND_CODE_NOT_FOUND") }
        }
        addFriend(A, " ${friendCode(A)} ").andExpect {
            status { isBadRequest() }
            jsonPath("$.error.code") { value("CANNOT_ADD_SELF") }
        }
    }

    @Test
    fun `코드를 비우면 400이다`() {
        post(A, "/friends", """{"friend_code": " "}""").andExpect {
            status { isBadRequest() }
            jsonPath("$.error.code") { value("INVALID_REQUEST") }
        }
    }

    @Test
    fun `이미 보낸 요청이 있으면 409이고 이미 친구면 409다`() {
        val code = friendCode(B)
        addFriend(A, code)
        addFriend(A, code).andExpect {
            status { isConflict() }
            jsonPath("$.error.code") { value("FRIEND_REQUEST_EXISTS") }
        }

        val requestId = requests(B).readLong("$.items[0].request_id")
        post(B, "/friends/requests/$requestId/accept")
        addFriend(A, code).andExpect {
            status { isConflict() }
            jsonPath("$.error.code") { value("ALREADY_FRIEND") }
        }
        addFriend(B, friendCode(A)).andExpect { jsonPath("$.error.code") { value("ALREADY_FRIEND") } }
    }

    @Test
    fun `탈퇴한 사람의 코드는 없는 코드다`() {
        val code = friendCode(B)
        jdbcTemplate.update("UPDATE users SET deleted_at = now() WHERE id = ?", B)

        addFriend(A, code).andExpect { jsonPath("$.error.code") { value("FRIEND_CODE_NOT_FOUND") } }
    }

    // 삭제

    @Test
    fun `한쪽이 삭제하면 두 사람의 목록에서 모두 사라진다`() {
        makeFriends(A, B)

        delete(B, "/friends/$A").andExpect { status { isNoContent() } }

        friends(A).andExpect { jsonPath("$.items.length()") { value(0) } }
        friends(B).andExpect { jsonPath("$.items.length()") { value(0) } }
        delete(A, "/friends/$B").andExpect {
            status { isNotFound() }
            jsonPath("$.error.code") { value("FRIEND_NOT_FOUND") }
        }
        // 삭제한 뒤에는 다시 요청할 수 있다
        addFriend(A, friendCode(B)).andExpect { status { isCreated() } }
    }

    @Test
    fun `친구가 아니면 삭제가 404이고 요청 중인 사이도 지우지 않는다`() {
        addFriend(A, friendCode(B))

        delete(A, "/friends/$B").andExpect { jsonPath("$.error.code") { value("FRIEND_NOT_FOUND") } }
        requests(B).andExpect { jsonPath("$.items.length()") { value(1) } }
    }

    // 차단

    @Test
    fun `B가 A를 차단하면 친구에서 빠지고 A의 요청은 없는 코드처럼 404다`() {
        makeFriends(A, B)

        post(B, "/friends/$A/block").andExpect { status { isNoContent() } }

        friends(A).andExpect { jsonPath("$.items.length()") { value(0) } }
        friends(B).andExpect { jsonPath("$.items.length()") { value(0) } }
        addFriend(A, friendCode(B)).andExpect {
            status { isNotFound() }
            jsonPath("$.error.code") { value("FRIEND_CODE_NOT_FOUND") }
            jsonPath("$.error.message") { value("friend code not found") }
        }
        requests(B).andExpect { jsonPath("$.items.length()") { value(0) } }
    }

    @Test
    fun `요청을 보낸 사람을 차단하면 그 요청이 사라지고 옛 요청 id로는 수락할 수 없다`() {
        addFriend(A, friendCode(B))
        val requestId = requests(B).readLong("$.items[0].request_id")

        post(B, "/friends/$A/block").andExpect { status { isNoContent() } }
        // 이미 차단했으면 다시 차단해도 그대로다
        post(B, "/friends/$A/block").andExpect { status { isNoContent() } }
        // 차단당한 쪽에서는 관계가 없는 것처럼 보인다
        post(A, "/friends/$B/block").andExpect { jsonPath("$.error.code") { value("FRIEND_NOT_FOUND") } }

        requests(B).andExpect { jsonPath("$.items.length()") { value(0) } }
        post(B, "/friends/requests/$requestId/accept").andExpect {
            status { isNotFound() }
            jsonPath("$.error.code") { value("FRIEND_REQUEST_NOT_FOUND") }
        }
        addFriend(A, friendCode(B)).andExpect { jsonPath("$.error.code") { value("FRIEND_CODE_NOT_FOUND") } }
    }

    @Test
    fun `내가 보낸 요청 중인 상대도 차단할 수 있다`() {
        addFriend(A, friendCode(B))

        post(A, "/friends/$B/block").andExpect { status { isNoContent() } }

        requests(B).andExpect { jsonPath("$.items.length()") { value(0) } }
        addFriend(B, friendCode(A)).andExpect { jsonPath("$.error.code") { value("FRIEND_CODE_NOT_FOUND") } }
    }

    @Test
    fun `차단한 사람도 차단당한 사람의 코드로 요청하면 404다`() {
        makeFriends(A, B)
        post(B, "/friends/$A/block").andExpect { status { isNoContent() } }

        addFriend(B, friendCode(A)).andExpect {
            status { isNotFound() }
            jsonPath("$.error.code") { value("FRIEND_CODE_NOT_FOUND") }
        }
    }

    @Test
    fun `친구도 요청 중도 아닌 사람과 나 자신은 차단할 수 없다`() {
        post(A, "/friends/$C/block").andExpect {
            status { isNotFound() }
            jsonPath("$.error.code") { value("FRIEND_NOT_FOUND") }
        }
        post(A, "/friends/999999/block").andExpect { jsonPath("$.error.code") { value("FRIEND_NOT_FOUND") } }
        post(A, "/friends/$A/block").andExpect {
            status { isBadRequest() }
            jsonPath("$.error.code") { value("INVALID_REQUEST") }
        }
    }

    // 차단 목록과 해제

    @Test
    fun `차단 목록에는 내가 차단한 사람만 최근 순으로 보인다`() {
        makeFriends(A, B)
        addFriend(C, friendCode(B))
        post(B, "/friends/$A/block")
        post(B, "/friends/$C/block")

        blocks(B).andExpect {
            status { isOk() }
            jsonPath("$.items.length()") { value(2) }
            jsonPath("$.items[0].user_id") { value(C) }
            jsonPath("$.items[0].nickname") { value("테스트$C") }
            jsonPath("$.items[0].blocked_at") { value(matchesPattern(".+\\+09:00")) }
            jsonPath("$.items[1].user_id") { value(A) }
        }
        // 나를 차단한 사람은 보이지 않는다
        blocks(A).andExpect { jsonPath("$.items.length()") { value(0) } }
        blocks(C).andExpect { jsonPath("$.items.length()") { value(0) } }
    }

    @Test
    fun `차단한 사람이 탈퇴하면 차단 목록에서 빠진다`() {
        makeFriends(A, B)
        post(B, "/friends/$A/block")
        jdbcTemplate.update("UPDATE users SET deleted_at = now() WHERE id = ?", A)

        blocks(B).andExpect { jsonPath("$.items.length()") { value(0) } }
    }

    @Test
    fun `차단을 풀면 친구로 돌아가지 않고 두 사람 모두 다시 요청할 수 있다`() {
        makeFriends(A, B)
        post(B, "/friends/$A/block")

        delete(B, "/friends/$A/block").andExpect { status { isNoContent() } }

        blocks(B).andExpect { jsonPath("$.items.length()") { value(0) } }
        friends(A).andExpect { jsonPath("$.items.length()") { value(0) } }
        friends(B).andExpect { jsonPath("$.items.length()") { value(0) } }
        addFriend(A, friendCode(B)).andExpect {
            status { isCreated() }
            jsonPath("$.status") { value("pending") }
        }
        // 차단한 사람도 요청할 수 있어서 A의 요청을 받아 친구가 된다
        addFriend(B, friendCode(A)).andExpect { jsonPath("$.status") { value("accepted") } }
    }

    @Test
    fun `나를 차단한 사람의 차단은 풀 수 없다`() {
        makeFriends(A, B)
        post(B, "/friends/$A/block")

        delete(A, "/friends/$B/block").andExpect {
            status { isNotFound() }
            jsonPath("$.error.code") { value("FRIEND_NOT_FOUND") }
        }
        blocks(B).andExpect { jsonPath("$.items[0].user_id") { value(A) } }
        addFriend(A, friendCode(B)).andExpect { jsonPath("$.error.code") { value("FRIEND_CODE_NOT_FOUND") } }
    }

    @Test
    fun `차단하지 않은 사람은 해제할 수 없고 친구 관계와 요청은 그대로다`() {
        makeFriends(A, B)
        addFriend(A, friendCode(C))

        for ((user, target) in listOf(A to B, A to C, C to A, A to D, A to A, A to 999_999L)) {
            delete(user, "/friends/$target/block").andExpect {
                status { isNotFound() }
                jsonPath("$.error.code") { value("FRIEND_NOT_FOUND") }
            }
        }
        friends(A).andExpect { jsonPath("$.items[0].user_id") { value(B) } }
        requests(C).andExpect { jsonPath("$.items[0].user_id") { value(A) } }
    }

    // 탈퇴

    @Test
    fun `탈퇴하면 그 사람의 관계가 모두 지워져 상대의 친구 목록, 받은 요청, 차단 목록에서 사라진다`() {
        val leaver = newUser()
        makeFriends(A, leaver)
        addFriend(leaver, friendCode(B)).andExpect { status { isCreated() } }
        addFriend(leaver, friendCode(C)).andExpect { status { isCreated() } }
        post(C, "/friends/$leaver/block").andExpect { status { isNoContent() } }
        addFriend(D, friendCode(leaver)).andExpect { status { isCreated() } }
        makeFriends(A, B)

        delete(leaver, "/users/me").andExpect { status { isNoContent() } }

        assertThat(
            jdbcTemplate.queryForObject(
                "SELECT count(*) FROM friendships WHERE user_id = ? OR friend_id = ?",
                Long::class.java,
                leaver,
                leaver,
            ),
        ).isZero()
        friends(A).andExpect {
            jsonPath("$.items.length()") { value(1) }
            jsonPath("$.items[0].user_id") { value(B) }
        }
        requests(B).andExpect { jsonPath("$.items.length()") { value(0) } }
        blocks(C).andExpect { jsonPath("$.items.length()") { value(0) } }
        sent(D).andExpect { jsonPath("$.items.length()") { value(0) } }
    }

    // 동시 요청

    @Test
    fun `서로 동시에 요청하면 행은 하나만 남고 둘 다 친구가 된다`() {
        repeat(5) {
            val codeOfA = friendCode(A)
            val codeOfB = friendCode(B)
            val start = CountDownLatch(1)
            val pool = Executors.newFixedThreadPool(2)
            try {
                val results =
                    listOf(A to codeOfB, B to codeOfA)
                        .map { (user, code) ->
                            pool.submit<Int> {
                                start.await()
                                addFriend(user, code).andReturn().response.status
                            }
                        }.also { start.countDown() }
                        .map { it.get(10, TimeUnit.SECONDS) }

                assertThat(results).containsExactlyInAnyOrder(201, 200)
            } finally {
                pool.shutdown()
            }
            assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM friendships", Long::class.java)).isEqualTo(1L)
            friends(A).andExpect { jsonPath("$.items[0].user_id") { value(B) } }
            friends(B).andExpect { jsonPath("$.items[0].user_id") { value(A) } }
            jdbcTemplate.update("DELETE FROM friendships")
        }
    }

    // 목록

    @Test
    fun `함께한 약속 수는 둘 다 참여한 약속만 세고 취소된 약속은 빼며 탈퇴한 친구는 목록에서 빠진다`() {
        makeFriends(A, B)
        makeFriends(A, C)
        makeFriends(A, D)
        appointment("FR0001", "collecting", A to "joined", B to "joined")
        appointment("FR0002", "resulted", A to "joined", B to "joined", C to "joined")
        appointment("FR0003", "cancelled", A to "joined", B to "joined")
        appointment("FR0004", "collecting", A to "joined", C to "declined")
        jdbcTemplate.update("UPDATE users SET deleted_at = now() WHERE id = ?", D)

        friends(A).andExpect {
            jsonPath("$.items.length()") { value(2) }
            jsonPath("$.items[0].user_id") { value(B) }
            jsonPath("$.items[0].appointment_count") { value(2) }
            jsonPath("$.items[1].user_id") { value(C) }
            jsonPath("$.items[1].appointment_count") { value(1) }
        }
    }

    private fun friendCode(user: Long): String =
        mockMvc
            .get("/users/me/friend-code") { header("Authorization", TestTokens.bearer(user)) }
            .andExpect { status { isOk() } }
            .readString("$.friend_code")

    private fun addFriend(
        user: Long,
        code: String,
    ) = post(user, "/friends", """{"friend_code": "$code"}""")

    private fun makeFriends(
        requester: Long,
        receiver: Long,
    ) {
        addFriend(requester, friendCode(receiver)).andExpect { status { isCreated() } }
        val requestId = requests(receiver).readLong("$.items[0].request_id")
        post(receiver, "/friends/requests/$requestId/accept").andExpect { status { isNoContent() } }
    }

    private fun friends(user: Long) = mockMvc.get("/friends") { header("Authorization", TestTokens.bearer(user)) }

    private fun requests(user: Long) = mockMvc.get("/friends/requests") { header("Authorization", TestTokens.bearer(user)) }

    private fun sent(user: Long) = mockMvc.get("/friends/requests/sent") { header("Authorization", TestTokens.bearer(user)) }

    private fun notifications(user: Long) = mockMvc.get("/notifications") { header("Authorization", TestTokens.bearer(user)) }

    private fun registerDevice(
        user: Long,
        token: String,
    ) = post(user, "/devices", """{"token": "$token", "platform": "android"}""").andExpect { status { isNoContent() } }

    private fun blocks(user: Long) = mockMvc.get("/friends/blocks") { header("Authorization", TestTokens.bearer(user)) }

    /** 탈퇴 테스트용 사용자예요. 탈퇴하면 되돌리지 않아서 고정 id(A~D)를 쓰지 않아요 */
    private fun newUser(): Long =
        checkNotNull(
            jdbcTemplate.queryForObject(
                "INSERT INTO users (login_type, provider_sub, nickname, created_at) VALUES ('kakao', ?, '떠날사람', now()) RETURNING id",
                Long::class.java,
                "friend-leaver-${UUID.randomUUID()}",
            ),
        )

    private fun post(
        user: Long,
        path: String,
        body: String? = null,
    ) = mockMvc.post(path) {
        header("Authorization", TestTokens.bearer(user))
        if (body != null) {
            contentType = MediaType.APPLICATION_JSON
            content = body
        }
    }

    private fun delete(
        user: Long,
        path: String,
    ) = mockMvc.delete(path) { header("Authorization", TestTokens.bearer(user)) }

    private fun appointment(
        inviteCode: String,
        status: String,
        vararg participants: Pair<Long, String>,
    ) {
        val id =
            jdbcTemplate.queryForObject(
                """
                INSERT INTO appointments (creator_id, title, starts_at, invite_code, status, created_at)
                VALUES (?, '약속', now(), ?, ?, now()) RETURNING id
                """.trimIndent(),
                Long::class.java,
                participants.first().first,
                inviteCode,
                status,
            )
        participants.forEach { (user, participantStatus) ->
            jdbcTemplate.update(
                "INSERT INTO appointment_participants (appointment_id, user_id, status, joined_at) VALUES (?, ?, ?, now())",
                id,
                user,
                participantStatus,
            )
        }
    }

    private fun ResultActionsDsl.readString(path: String): String = JsonPath.read(andReturn().response.contentAsString, path)

    private fun ResultActionsDsl.readLong(path: String): Long = JsonPath.read<Number>(andReturn().response.contentAsString, path).toLong()

    private companion object {
        const val A = 91L
        const val B = 92L
        const val C = 93L
        const val D = 94L
    }
}
