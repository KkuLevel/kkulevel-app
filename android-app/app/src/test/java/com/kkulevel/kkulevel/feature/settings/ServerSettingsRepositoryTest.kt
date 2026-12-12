package com.kkulevel.kkulevel.feature.settings

import com.kkulevel.kkulevel.core.network.KkuApiException
import com.kkulevel.kkulevel.core.network.KkuNetworkJson
import com.kkulevel.kkulevel.data.model.LoginType
import com.kkulevel.kkulevel.feature.settings.data.NotificationKey
import com.kkulevel.kkulevel.feature.settings.data.NotificationSettings
import com.kkulevel.kkulevel.feature.settings.data.NotificationSettingsPatch
import com.kkulevel.kkulevel.feature.settings.data.ServerSettingsRepository
import com.kkulevel.kkulevel.feature.settings.data.SettingsApi
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonObject
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.MediaType.Companion.toMediaType
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class ServerSettingsRepositoryTest {
    private val server = MockWebServer()
    private lateinit var repository: ServerSettingsRepository

    @Before
    fun setUp() {
        server.start()
        val retrofit =
            Retrofit
                .Builder()
                .baseUrl(server.url("/"))
                .addConverterFactory(KkuNetworkJson.asConverterFactory("application/json".toMediaType()))
                .build()
        repository = ServerSettingsRepository(retrofit.create(SettingsApi::class.java))
    }

    @After
    fun tearDown() {
        server.close()
    }

    private fun enqueue(
        body: String,
        code: Int = 200,
    ) = server.enqueue(
        MockResponse
            .Builder()
            .code(code)
            .addHeader("Content-Type", "application/json")
            .body(body)
            .build(),
    )

    @Test
    fun `설정을 불러온다`() =
        runTest {
            enqueue("""{"submitted":true,"result":false,"feedback_request":true,"friend_request":false}""")

            val settings = repository.getNotificationSettings()

            val request = server.takeRequest()
            assertEquals("GET", request.method)
            assertEquals("/users/me/notification-settings", request.url.encodedPath)
            assertEquals(
                NotificationSettings(submitted = true, result = false, feedbackRequest = true, friendRequest = false),
                settings,
            )
        }

    @Test
    fun `바꾼 키만 보내고 서버가 돌려준 전체 값을 쓴다`() =
        runTest {
            enqueue("""{"submitted":false,"result":false,"feedback_request":true,"friend_request":true}""")

            val saved = repository.updateNotificationSettings(NotificationSettingsPatch.of(NotificationKey.RESULT, false))

            val request = server.takeRequest()
            assertEquals("PATCH", request.method)
            assertEquals("/users/me/notification-settings", request.url.encodedPath)
            val body = KkuNetworkJson.parseToJsonElement(request.body!!.utf8()).jsonObject
            assertEquals(setOf("result"), body.keys)
            assertEquals("false", body["result"].toString())
            assertEquals(NotificationSettings(submitted = false, result = false, feedbackRequest = true), saved)
        }

    @Test
    fun `피드백 요청 키는 snake_case로 보낸다`() =
        runTest {
            enqueue("""{"submitted":true,"result":true,"feedback_request":false,"friend_request":true}""")

            repository.updateNotificationSettings(NotificationSettingsPatch.of(NotificationKey.FEEDBACK_REQUEST, false))

            val body = KkuNetworkJson.parseToJsonElement(server.takeRequest().body!!.utf8()).jsonObject
            assertEquals(setOf("feedback_request"), body.keys)
        }

    @Test
    fun `친구 요청 키는 friend_request로 보내고 응답에서 읽는다`() =
        runTest {
            enqueue("""{"submitted":true,"result":true,"feedback_request":true,"friend_request":false}""")

            val saved =
                repository.updateNotificationSettings(NotificationSettingsPatch.of(NotificationKey.FRIEND_REQUEST, false))

            val body = KkuNetworkJson.parseToJsonElement(server.takeRequest().body!!.utf8()).jsonObject
            assertEquals(setOf("friend_request"), body.keys)
            assertEquals("false", body["friend_request"].toString())
            assertEquals(NotificationSettings(friendRequest = false), saved)
        }

    @Test
    fun `내 정보에서 로그인 방식과 이메일을 읽는다`() =
        runTest {
            enqueue(
                """{"id":1,"nickname":"검증","profile_image_path":null,"login_type":"email","email":"minji@example.com","onboarded":true,"terms_agreed":true}""",
            )

            val me = repository.getMe()

            val request = server.takeRequest()
            assertEquals("GET", request.method)
            assertEquals("/users/me", request.url.encodedPath)
            assertEquals(LoginType.EMAIL, me.loginType)
            assertEquals("minji@example.com", me.email)
        }

    @Test
    fun `소셜 계정은 이메일이 null이다`() =
        runTest {
            enqueue(
                """{"id":1,"nickname":"검증","profile_image_path":null,"login_type":"kakao","email":null,"onboarded":true,"terms_agreed":true}""",
            )

            val me = repository.getMe()

            assertEquals(LoginType.KAKAO, me.loginType)
            assertNull(me.email)
        }

    @Test
    fun `이메일 변경은 새 이메일과 지금 비밀번호를 PUT으로 보낸다`() =
        runTest {
            enqueue(
                """{"id":1,"nickname":"검증","profile_image_path":null,"login_type":"email","email":"new@example.com","onboarded":true,"terms_agreed":true}""",
            )

            val me = repository.changeEmail("new@example.com", "password1")

            val request = server.takeRequest()
            assertEquals("PUT", request.method)
            assertEquals("/users/me/email", request.url.encodedPath)
            val body = KkuNetworkJson.parseToJsonElement(request.body!!.utf8()).jsonObject
            assertEquals(setOf("email", "current_password"), body.keys)
            assertEquals("\"new@example.com\"", body["email"].toString())
            assertEquals("new@example.com", me.email)
        }

    @Test
    fun `비밀번호 변경은 204를 받는다`() =
        runTest {
            server.enqueue(MockResponse.Builder().code(204).build())

            repository.changePassword("password1", "newpassword2")

            val request = server.takeRequest()
            assertEquals("PUT", request.method)
            assertEquals("/users/me/password", request.url.encodedPath)
            val body = KkuNetworkJson.parseToJsonElement(request.body!!.utf8()).jsonObject
            assertEquals(setOf("current_password", "new_password"), body.keys)
        }

    @Test
    fun `지금 비밀번호가 틀리면 AUTH_WRONG_PASSWORD로 알린다`() =
        runTest {
            enqueue("""{"error":{"code":"AUTH_WRONG_PASSWORD","message":"current password is incorrect"}}""", code = 400)

            try {
                repository.changePassword("wrong", "newpassword2")
                fail("400인데 성공했어요")
            } catch (e: KkuApiException) {
                assertEquals("AUTH_WRONG_PASSWORD", e.code)
                assertEquals(400, e.status)
            }
        }

    private suspend fun assertFails(
        code: String,
        status: Int,
        request: suspend () -> Unit,
    ) {
        enqueue("""{"error":{"code":"$code","message":"test"}}""", code = status)
        try {
            request()
            fail("$status 인데 성공했어요")
        } catch (e: KkuApiException) {
            assertEquals(code, e.code)
            assertEquals(status, e.status)
        }
    }

    @Test
    fun `이미 가입된 이메일이면 AUTH_EMAIL_TAKEN으로 알린다`() =
        runTest {
            assertFails("AUTH_EMAIL_TAKEN", 409) { repository.changeEmail("taken@example.com", "password1") }
        }

    @Test
    fun `소셜 계정이면 AUTH_NOT_EMAIL_ACCOUNT로 알린다`() =
        runTest {
            assertFails("AUTH_NOT_EMAIL_ACCOUNT", 403) { repository.changeEmail("new@example.com", "password1") }
            assertFails("AUTH_NOT_EMAIL_ACCOUNT", 403) { repository.changePassword("password1", "newpassword2") }
        }

    @Test
    fun `너무 자주 시도하면 RATE_LIMITED로 알린다`() =
        runTest {
            assertFails("RATE_LIMITED", 429) { repository.changeEmail("new@example.com", "password1") }
            assertFails("RATE_LIMITED", 429) { repository.changePassword("password1", "newpassword2") }
        }

    @Test
    fun `실패하면 서버 에러 코드로 알린다`() =
        runTest {
            enqueue("""{"error":{"code":"UNAUTHORIZED","message":"authentication required"}}""", code = 401)

            try {
                repository.getNotificationSettings()
                fail("401인데 성공했어요")
            } catch (e: KkuApiException) {
                assertEquals("UNAUTHORIZED", e.code)
                assertEquals(401, e.status)
            }
        }
}
