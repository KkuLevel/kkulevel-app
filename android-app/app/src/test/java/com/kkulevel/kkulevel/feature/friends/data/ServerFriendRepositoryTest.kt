package com.kkulevel.kkulevel.feature.friends.data

import com.kkulevel.kkulevel.core.network.KkuApiException
import com.kkulevel.kkulevel.core.network.KkuNetworkJson
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class ServerFriendRepositoryTest {
    private val server = MockWebServer()
    private lateinit var repository: ServerFriendRepository

    @Before
    fun setUp() {
        server.start()
        val retrofit =
            Retrofit
                .Builder()
                .baseUrl(server.url("/"))
                .client(OkHttpClient())
                .addConverterFactory(KkuNetworkJson.asConverterFactory("application/json".toMediaType()))
                .build()
        repository = ServerFriendRepository(retrofit.create(FriendApi::class.java))
    }

    @After
    fun tearDown() {
        server.close()
    }

    private fun enqueue(body: String, code: Int = 200) =
        server.enqueue(
            MockResponse
                .Builder()
                .code(code)
                .addHeader("Content-Type", "application/json")
                .body(body)
                .build(),
        )

    private fun noContent() = server.enqueue(MockResponse.Builder().code(204).build())

    private fun error(code: String, status: Int) = enqueue("""{"error":{"code":"$code","message":"x"}}""", status)

    private fun next(): RecordedRequest = server.takeRequest()

    private fun RecordedRequest.assertCall(method: String, path: String) {
        assertEquals(method, this.method)
        assertEquals(path, url.encodedPath)
    }

    @Test
    fun 목록과_받은_요청과_내_코드를_서버_필드로_읽는다() = runTest {
        enqueue("""{"items":[{"user_id":12,"nickname":"민지","appointment_count":3}]}""")
        assertEquals(listOf(Friend(12, "민지", 3)), repository.getFriends().items)
        next().assertCall("GET", "/friends")

        enqueue("""{"items":[{"request_id":5,"user_id":11,"nickname":"지훈","created_at":"2026-12-09T10:00:00+09:00"}]}""")
        assertEquals(listOf(FriendRequest(5, 11, "지훈", "2026-12-09T10:00:00+09:00")), repository.getRequests().items)
        next().assertCall("GET", "/friends/requests")

        enqueue("""{"friend_code":"KX7M2Q9A"}""")
        assertEquals("KX7M2Q9A", repository.getMyFriendCode().friendCode)
        next().assertCall("GET", "/users/me/friend-code")
    }

    @Test
    fun 친구_요청은_friend_code를_보내고_결과_상태를_읽는다() = runTest {
        enqueue("""{"status":"pending"}""", 201)
        assertFalse(repository.addFriend(AddFriendRequest("KX7M2Q9A")).becameFriends)
        next().let {
            it.assertCall("POST", "/friends")
            val body = KkuNetworkJson.parseToJsonElement(it.body!!.utf8()).jsonObject
            assertEquals("KX7M2Q9A", body.getValue("friend_code").jsonPrimitive.content)
        }

        enqueue("""{"status":"accepted"}""")
        assertTrue(repository.addFriend(AddFriendRequest("KX7M2Q9A")).becameFriends)
        next()
    }

    @Test
    fun 수락_거절_삭제_차단의_경로가_서버와_같다() = runTest {
        noContent()
        repository.acceptRequest(5)
        next().assertCall("POST", "/friends/requests/5/accept")

        noContent()
        repository.declineRequest(6)
        next().assertCall("POST", "/friends/requests/6/decline")

        noContent()
        repository.deleteFriend(12)
        next().assertCall("DELETE", "/friends/12")

        noContent()
        repository.blockFriend(13)
        next().assertCall("POST", "/friends/13/block")
    }

    @Test
    fun 보낸_요청과_차단_목록을_서버_필드로_읽는다() = runTest {
        enqueue("""{"items":[{"request_id":7,"user_id":22,"nickname":"지우","created_at":"2026-12-11T18:30:00+09:00"}]}""")
        assertEquals(listOf(SentFriendRequest(7, 22, "지우", "2026-12-11T18:30:00+09:00")), repository.getSentRequests())
        next().assertCall("GET", "/friends/requests/sent")

        enqueue("""{"items":[{"user_id":31,"nickname":"준호","blocked_at":"2026-11-30T21:00:00+09:00"}]}""")
        assertEquals(listOf(BlockedUser(31, "준호", "2026-11-30T21:00:00+09:00")), repository.getBlockedUsers())
        next().assertCall("GET", "/friends/blocks")
    }

    @Test
    fun 요청_취소와_차단_해제의_경로가_서버와_같다() = runTest {
        noContent()
        repository.cancelRequest(7)
        next().assertCall("DELETE", "/friends/requests/7")

        noContent()
        repository.unblock(31)
        next().assertCall("DELETE", "/friends/31/block")

        error(FriendErrorCodes.FRIEND_REQUEST_NOT_FOUND, 404)
        try {
            repository.cancelRequest(8)
            fail("cancel must fail")
        } catch (e: KkuApiException) {
            assertEquals(FriendErrorCodes.FRIEND_REQUEST_NOT_FOUND, e.code)
            assertEquals(404, e.status)
        }
        next()

        error(FriendErrorCodes.FRIEND_NOT_FOUND, 404)
        try {
            repository.unblock(32)
            fail("unblock must fail")
        } catch (e: KkuApiException) {
            assertEquals(FriendErrorCodes.FRIEND_NOT_FOUND, e.code)
        }
    }

    @Test
    fun 서버_에러_코드와_상태를_KkuApiException으로_돌려준다() = runTest {
        val cases =
            listOf(
                FriendErrorCodes.FRIEND_CODE_NOT_FOUND to 404,
                FriendErrorCodes.CANNOT_ADD_SELF to 400,
                FriendErrorCodes.ALREADY_FRIEND to 409,
                FriendErrorCodes.FRIEND_REQUEST_EXISTS to 409,
            )
        for ((code, status) in cases) {
            error(code, status)
            try {
                repository.addFriend(AddFriendRequest("KX7M2Q9A"))
                fail("$code must fail")
            } catch (e: KkuApiException) {
                assertEquals(code, e.code)
                assertEquals(status, e.status)
            }
            next()
        }

        error(FriendErrorCodes.FRIEND_NOT_FOUND, 404)
        try {
            repository.deleteFriend(99)
            fail("delete must fail")
        } catch (e: KkuApiException) {
            assertEquals(FriendErrorCodes.FRIEND_NOT_FOUND, e.code)
        }
    }
}
