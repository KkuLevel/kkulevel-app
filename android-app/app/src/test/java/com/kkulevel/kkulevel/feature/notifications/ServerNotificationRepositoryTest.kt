package com.kkulevel.kkulevel.feature.notifications

import com.kkulevel.kkulevel.core.network.KkuApiException
import com.kkulevel.kkulevel.core.network.ApiItems
import com.kkulevel.kkulevel.core.network.KkuNetworkJson
import com.kkulevel.kkulevel.feature.notifications.data.NotificationItem
import com.kkulevel.kkulevel.feature.notifications.data.NotificationApi
import com.kkulevel.kkulevel.feature.notifications.data.ServerNotificationRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.MediaType.Companion.toMediaType
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.time.Clock
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset

private fun notificationJson(
    id: Long,
    type: String = "result",
    readAt: String? = null,
) = """{"id":$id,"type":"$type","appointment_id":7,"title":"결과가 나왔어요","body":"본문",
"created_at":"2026-12-12T21:0$id:00+09:00","read_at":${readAt?.let { "\"$it\"" } ?: "null"}}"""

private fun item(id: Long) =
    NotificationItem(
        id = id,
        type = "result",
        title = "t",
        body = "b",
        createdAt = OffsetDateTime.parse("2026-12-12T21:00:00+09:00"),
    )

class ServerNotificationRepositoryTest {
    private val server = MockWebServer()
    private val clock = Clock.fixed(Instant.parse("2026-12-12T13:00:00Z"), ZoneOffset.UTC)
    private lateinit var repository: ServerNotificationRepository

    @Before
    fun setUp() {
        server.start()
        val retrofit =
            Retrofit
                .Builder()
                .baseUrl(server.url("/"))
                .addConverterFactory(KkuNetworkJson.asConverterFactory("application/json".toMediaType()))
                .build()
        repository = ServerNotificationRepository(retrofit.create(NotificationApi::class.java), clock)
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

    private fun noContent() = server.enqueue(MockResponse.Builder().code(204).build())

    private fun list(vararg json: String) = enqueue("""{"items":[${json.joinToString(",")}]}""")

    @Test
    fun `목록을 불러와 items에 그대로 담는다`() =
        runTest {
            list(notificationJson(2), notificationJson(1, type = "submitted", readAt = "2026-12-12T21:30:00+09:00"))

            repository.refresh()

            val request = server.takeRequest()
            assertEquals("GET", request.method)
            assertEquals("/notifications", request.url.encodedPath)
            val items = repository.items.value!!
            assertEquals(listOf(2L, 1L), items.map { it.id })
            assertEquals(7L, items[0].appointmentId)
            assertEquals(OffsetDateTime.parse("2026-12-12T21:02:00+09:00"), items[0].createdAt)
            assertTrue(items[0].isUnread)
            assertFalse(items[1].isUnread)
            assertEquals(NotificationTarget.from("result", 7), items[0].target)
        }

    @Test
    fun `하나 읽으면 그 알림만 읽음으로 바꾼다`() =
        runTest {
            list(notificationJson(2), notificationJson(1))
            repository.refresh()
            server.takeRequest()
            noContent()

            repository.markRead(1)

            val request = server.takeRequest()
            assertEquals("POST", request.method)
            assertEquals("/notifications/1/read", request.url.encodedPath)
            val items = repository.items.value!!
            assertTrue(items.first { it.id == 2L }.isUnread)
            assertEquals(OffsetDateTime.now(clock), items.first { it.id == 1L }.readAt)
        }

    @Test
    fun `모두 읽으면 안 읽은 알림만 지금 시각으로 바꾼다`() =
        runTest {
            val readAt = "2026-12-12T21:30:00+09:00"
            list(notificationJson(2), notificationJson(1, readAt = readAt))
            repository.refresh()
            server.takeRequest()
            noContent()

            repository.markAllRead()

            assertEquals("/notifications/read-all", server.takeRequest().url.encodedPath)
            val items = repository.items.value!!
            assertEquals(OffsetDateTime.now(clock), items.first { it.id == 2L }.readAt)
            assertEquals(OffsetDateTime.parse(readAt), items.first { it.id == 1L }.readAt)
        }

    @Test
    fun `읽음 처리가 실패하면 서버 에러 코드로 알리고 목록은 그대로 둔다`() =
        runTest {
            list(notificationJson(1))
            repository.refresh()
            server.takeRequest()
            enqueue("""{"error":{"code":"NOTIFICATION_NOT_FOUND","message":"notification 1 not found"}}""", code = 404)

            try {
                repository.markRead(1)
                fail("404인데 성공했어요")
            } catch (e: KkuApiException) {
                assertEquals("NOTIFICATION_NOT_FOUND", e.code)
                assertEquals(404, e.status)
            }

            assertTrue(repository.items.value!!.single().isUnread)
        }

    @Test
    fun `모르는 종류도 목록 파싱은 깨지지 않는다`() =
        runTest {
            list(notificationJson(1, type = "event_news"))

            repository.refresh()

            assertNull(repository.items.value!!.single().target)
        }

    @Test
    fun `계정 상태를 비우면 불러온 목록이 사라진다`() =
        runTest {
            list(notificationJson(1))
            repository.refresh()

            repository.clearAccountState()

            assertNull(repository.items.value)
        }

    @Test
    fun 멈춘_요청이_있어도_비우기는_바로_끝나고_늦은_응답은_반영되지_않는다() = runTest {
        val gate = CompletableDeferred<Unit>()
        val api =
            object : NotificationApi {
                override suspend fun list(): ApiItems<NotificationItem> {
                    gate.await()
                    return ApiItems(listOf(item(1)))
                }

                override suspend fun markRead(id: Long) = Unit

                override suspend fun markAllRead() = Unit
            }
        val repo = ServerNotificationRepository(api, clock)
        val refresh = launch { repo.refresh() }
        runCurrent()

        repo.clearAccountState()

        gate.complete(Unit)
        refresh.join()
        assertNull(repo.items.value)
    }

    @Test
    fun 비운_뒤_새로_시작한_불러오기는_반영된다() = runTest {
        list(notificationJson(1))
        repository.clearAccountState()

        repository.refresh()

        assertEquals(listOf(1L), repository.items.value!!.map { it.id })
    }
}
