package com.kkulevel.kkulevel.core.network

import com.kkulevel.kkulevel.core.session.SessionStore
import com.kkulevel.kkulevel.core.session.SessionRepository
import com.kkulevel.kkulevel.core.session.SessionUser
import com.kkulevel.kkulevel.core.session.SignInResult
import com.kkulevel.kkulevel.core.session.TokenPersistence
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Contextual
import kotlinx.serialization.Serializable
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.OffsetDateTime

class NetworkContractTest {
    @Serializable
    private data class AppointmentTime(@Contextual val startsAt: OffsetDateTime)

    @Test
    fun contextualAppointmentTimePreservesTheOffset() {
        val time = AppointmentTime(OffsetDateTime.parse("2026-12-24T19:00:00+09:00"))
        val wire = """{"starts_at":"2026-12-24T19:00:00+09:00"}"""
        assertEquals(wire, KkuNetworkJson.encodeToString(time))
        assertEquals(time, KkuNetworkJson.decodeFromString<AppointmentTime>(wire))
    }

    @Test
    fun parsesSnakeCaseAndSendsTheRequiredDevicePlatform() {
        val response = KkuNetworkJson.decodeFromString<SignInResult>(
            """{"access_token":"token","user":{"id":7,"nickname":"의권","onboarded":true,"is_new":false,"ignored":1}}""",
        )
        assertEquals("token", response.accessToken)
        assertTrue(response.user.onboarded)
        assertEquals("""{"token":"test","platform":"android"}""", KkuNetworkJson.encodeToString(RegisterDevice("test", "android")))
    }

    @Test
    fun socialLoginOmitsAMissingNonce() {
        assertEquals(
            """{"id_token":"test-id"}""",
            KkuNetworkJson.encodeToString(SocialLogin("test-id", null)),
        )
        assertEquals(
            """{"id_token":"test-id","nonce":"test-nonce"}""",
            KkuNetworkJson.encodeToString(SocialLogin("test-id", "test-nonce")),
        )
    }

    @Test
    fun onlyProtectedRequestsToTheApiReceiveTheSessionHeader() = runBlocking {
        val sessions = SessionStore(object : TokenPersistence {
            override suspend fun read(): String? = null
            override suspend fun save(token: String) = Unit
            override suspend fun clear() = Unit
        })
        sessions.install(SignInResult("active", SessionUser(1)))
        val client = OkHttpClient.Builder()
            .addInterceptor(SessionInterceptor("https://api.example/".toHttpUrl(), sessions, this))
            .addInterceptor { chain ->
                Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                    .code(200).message("OK").body("".toResponseBody()).build()
            }
            .build()
        fun bearer(url: String, restore: SessionRestoreToken? = null): String? {
            val request = Request.Builder().url(url).tag(SessionRestoreToken::class.java, restore).build()
            return client.newCall(request).execute().use { it.request.header("Authorization") }
        }
        assertNull(bearer("https://api.example/auth/login"))
        assertNull(bearer("https://api.example/auth/signup"))
        assertNull(bearer("https://api.example/auth/oauth/kakao"))
        assertNull(bearer("https://other.example/photos/7/thumb"))
        assertEquals("Bearer active", bearer("https://api.example/photos/7/thumb?v=123"))
        val restore = SessionRestoreToken("previous-login")
        assertNull(bearer("https://other.example/users/me", restore))
        assertEquals("Bearer active", bearer("https://api.example/photos/7/thumb", restore))
    }

    @Test
    fun startupRestoresTheSavedTokenOnlyAfterTheServerAcceptsIt() = runBlocking {
        val persistence = SavedToken()
        val store = SessionStore(persistence)
        val repository = restorationRepository(store) { 200 }

        assertEquals(SessionUser(7, "테스트", onboarded = true), repository.restore())
        assertEquals("previous-login", store.snapshot()?.token)
    }

    @Test
    fun startupClearsAnExpiredTokenAndKeepsTheUserSignedOut() = runBlocking {
        val persistence = SavedToken()
        val store = SessionStore(persistence)

        assertNull(restorationRepository(store) { 401 }.restore())
        assertNull(store.snapshot())
        assertNull(persistence.token)
    }

    @Test
    fun startupCanRetryWhenTheServerIsTemporarilyUnavailable() = runBlocking {
        val persistence = SavedToken()
        val store = SessionStore(persistence)
        var status = 503
        val repository = restorationRepository(store) { status }

        assertEquals(503, (runCatching { repository.restore() }.exceptionOrNull() as KkuApiException).status)
        assertNull(store.snapshot())
        assertEquals("previous-login", persistence.token)
        status = 200
        assertEquals(7L, repository.restore()?.id)
    }

    private fun CoroutineScope.restorationRepository(
        store: SessionStore,
        responseCode: () -> Int,
    ): SessionRepository {
        val origin = "https://api.example/".toHttpUrl()
        val client = OkHttpClient.Builder()
            .addInterceptor(SessionInterceptor(origin, store, this))
            .addInterceptor { chain ->
                val request = chain.request()
                assertEquals("/users/me", request.url.encodedPath)
                assertEquals("Bearer previous-login", request.header("Authorization"))
                assertNull(store.snapshot())
                Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
                    .code(responseCode()).message("fixture")
                    .body("""{"id":7,"nickname":"테스트","onboarded":true}""".toResponseBody()).build()
            }.build()
        val retrofit = Retrofit.Builder().baseUrl(origin).client(client)
            .addConverterFactory(KkuNetworkJson.asConverterFactory("application/json".toMediaType())).build()
        return SessionRepository(retrofit.create(AuthEndpoints::class.java), retrofit.create(DeviceEndpoints::class.java), store)
    }

    private class SavedToken : TokenPersistence {
        var token: String? = "previous-login"
        override suspend fun read() = token
        override suspend fun save(token: String) { this.token = token }
        override suspend fun clear() { token = null }
    }

    @Test
    fun logoutSendsTheDeviceBodyFirstAndClearsTheSessionEvenOnHttp500() = runBlocking {
        val sessions = SessionStore(object : TokenPersistence {
            override suspend fun read(): String? = null
            override suspend fun save(token: String) = Unit
            override suspend fun clear() = Unit
        })
        sessions.install(SignInResult("active", SessionUser(1)))
        val requests = mutableListOf<String>()
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val req = chain.request()
            requests += "${req.method} ${req.url.encodedPath}"
            val removeDevice = req.url.encodedPath == "/devices"
            if (removeDevice) {
                val payload = Buffer()
                requireNotNull(req.body).writeTo(payload)
                assertEquals("""{"token":"test-device"}""", payload.readUtf8())
            }
            val code = if (removeDevice) 204 else 500
            val text = if (removeDevice) "" else """{"error":{"code":"INTERNAL_ERROR"}}"""
            Response.Builder().request(req).protocol(Protocol.HTTP_1_1)
                .code(code).message("fixture").body(text.toResponseBody()).build()
        }.build()
        val retrofit = Retrofit.Builder().baseUrl("https://api.example/").client(client)
            .addConverterFactory(KkuNetworkJson.asConverterFactory("application/json".toMediaType()))
            .build()
        val repository = SessionRepository(
            retrofit.create(AuthEndpoints::class.java), retrofit.create(DeviceEndpoints::class.java),
            sessions, currentDeviceToken = { "test-device" },
        )

        val failure = runCatching { repository.logout() }.exceptionOrNull() as KkuApiException

        assertEquals(listOf("DELETE /devices", "POST /auth/logout"), requests)
        assertEquals("INTERNAL_ERROR", failure.code)
        assertNull(sessions.snapshot())
    }
}
