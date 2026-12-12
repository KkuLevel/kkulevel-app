package com.kkulevel.kkulevel.data

import com.kkulevel.kkulevel.core.network.KkuNetwork
import com.kkulevel.kkulevel.core.session.SessionStore
import com.kkulevel.kkulevel.core.session.SessionUser
import com.kkulevel.kkulevel.core.session.SignInResult
import com.kkulevel.kkulevel.core.session.TokenPersistence
import com.kkulevel.kkulevel.data.remote.AppointmentApi
import com.kkulevel.kkulevel.data.server.ServerAppointmentRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException

/** 공통 네트워크(`KkuNetwork`)에 저장소를 붙였을 때 인증 헤더와 401 처리를 확인해요 */
class ServerRepositoryAuthTest {
    private val server = MockWebServer()
    private val job = Job()
    private val waits = mutableListOf<Long>()
    private val persistence = InMemoryToken()
    private lateinit var sessions: SessionStore
    private lateinit var repository: ServerAppointmentRepository

    private class InMemoryToken : TokenPersistence {
        var token: String? = null

        override suspend fun read(): String? = token

        override suspend fun save(token: String) {
            this.token = token
        }

        override suspend fun clear() {
            token = null
        }
    }

    @Before
    fun setUp() {
        server.start()
        sessions = SessionStore(persistence)
        val network = KkuNetwork(server.url("/").toString(), sessions, CoroutineScope(Dispatchers.Unconfined + job))
        repository =
            ServerAppointmentRepository(
                network.retrofit.create(AppointmentApi::class.java),
                retryWait = { waits += it },
            )
    }

    @After
    fun tearDown() {
        job.cancel()
        server.close()
    }

    private fun jsonResponse(
        body: String,
        code: Int = 200,
    ) = MockResponse
        .Builder()
        .code(code)
        .addHeader("Content-Type", "application/json")
        .body(body)
        .build()

    @Test
    fun 로그인한_뒤_목록_요청에_Bearer_토큰이_붙는다() =
        runBlocking {
            sessions.install(SignInResult("test-token", SessionUser(1)))
            server.enqueue(jsonResponse("""{"items":[]}"""))

            assertTrue(repository.getAppointments().isEmpty())

            val request = server.takeRequest()
            assertEquals("/appointments", request.url.encodedPath)
            assertEquals("Bearer test-token", request.headers["Authorization"])
        }

    @Test
    fun 응답이_401이면_다시_시도하지_않고_세션을_만료시킨다() =
        runBlocking {
            sessions.install(SignInResult("test-token", SessionUser(1)))
            server.enqueue(jsonResponse("""{"error":{"code":"UNAUTHORIZED","message":"만료"}}""", 401))

            try {
                repository.getAppointments()
                fail("HttpException이 와야 해요")
            } catch (e: HttpException) {
                assertEquals(401, e.code())
            }

            assertEquals(1, server.requestCount)
            assertTrue(waits.isEmpty())
            // 인터셉터가 세션 만료를 비동기로 걸어 두므로 끝나기를 기다려요
            withTimeout(5_000) { sessions.state.first { it == null } }
            assertNull(sessions.state.value)
            assertNull(persistence.token)
        }

    @Test
    fun 로그인하지_않았으면_헤더를_붙이지_않는다() =
        runBlocking {
            server.enqueue(jsonResponse("""{"items":[]}"""))

            repository.getAppointments()

            assertNull(server.takeRequest().headers["Authorization"])
        }
}
