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
            enqueue("""{"submitted":true,"result":false,"feedback_request":true}""")

            val settings = repository.getNotificationSettings()

            val request = server.takeRequest()
            assertEquals("GET", request.method)
            assertEquals("/users/me/notification-settings", request.url.encodedPath)
            assertEquals(NotificationSettings(submitted = true, result = false, feedbackRequest = true), settings)
        }

    @Test
    fun `바꾼 키만 보내고 서버가 돌려준 전체 값을 쓴다`() =
        runTest {
            enqueue("""{"submitted":false,"result":false,"feedback_request":true}""")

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
            enqueue("""{"submitted":true,"result":true,"feedback_request":false}""")

            repository.updateNotificationSettings(NotificationSettingsPatch.of(NotificationKey.FEEDBACK_REQUEST, false))

            val body = KkuNetworkJson.parseToJsonElement(server.takeRequest().body!!.utf8()).jsonObject
            assertEquals(setOf("feedback_request"), body.keys)
        }

    @Test
    fun `로그인 방식은 내 정보의 login_type에서 읽는다`() =
        runTest {
            enqueue(
                """{"id":1,"nickname":"검증","profile_image_path":null,"login_type":"email","onboarded":true,"terms_agreed":true}""",
            )

            val loginType = repository.getLoginType()

            val request = server.takeRequest()
            assertEquals("GET", request.method)
            assertEquals("/users/me", request.url.encodedPath)
            assertEquals(LoginType.EMAIL, loginType)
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
