package com.kkulevel.kkulevel.data

import com.kkulevel.kkulevel.data.model.CreateAppointmentRequest
import com.kkulevel.kkulevel.data.model.FeedbackAnswer
import com.kkulevel.kkulevel.data.model.PhotoFile
import com.kkulevel.kkulevel.data.model.RatingItem
import com.kkulevel.kkulevel.data.model.UpdateAppointmentRequest
import com.kkulevel.kkulevel.data.model.UpdateMeRequest
import com.kkulevel.kkulevel.data.remote.AppointmentApi
import com.kkulevel.kkulevel.data.remote.FeedbackApi
import com.kkulevel.kkulevel.data.remote.OnboardingApi
import com.kkulevel.kkulevel.data.remote.PhotoApi
import com.kkulevel.kkulevel.data.server.ServerAppointmentRepository
import com.kkulevel.kkulevel.data.server.ServerFeedbackRepository
import com.kkulevel.kkulevel.data.server.ServerOnboardingRepository
import com.kkulevel.kkulevel.data.server.ServerPhotoRepository
import com.kkulevel.kkulevel.core.network.KkuNetworkJson
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.IOException
import java.time.OffsetDateTime
import java.util.concurrent.atomic.AtomicInteger

private const val SUMMARY =
    """{"id":1,"title":"브런치","starts_at":"2026-12-06T11:30:00+09:00","place":null,"status":"collecting",
"created_by_me":true,"my_submitted":false,"submitted_count":0,"participant_count":1}"""

private const val DETAIL =
    """{"id":1,"title":"브런치","starts_at":"2026-12-06T11:30:00+09:00","place":"성수","status":"collecting",
"invite_code":"MV4KZ8","created_by_me":true,"my_level":null,"submitted_count":0,"participant_count":1,
"participants":[{"is_me":true,"is_creator":true,"submitted":false}]}"""

private fun photoJson(
    id: Long,
    level: Int,
    slot: Int,
) = """{"id":$id,"level":$level,"slot":$slot,"image_url":"/photos/$id/image","thumb_url":"/photos/$id/thumb",
"created_at":"2026-12-01T12:00:00+09:00"}"""

private fun items(vararg json: String) = """{"items":[${json.joinToString(",")}]}"""

class ServerRepositoryTest {
    private val server = MockWebServer()
    private val failures = AtomicInteger(0)
    private lateinit var retrofit: Retrofit
    private val waits = mutableListOf<Long>()

    @Before
    fun setUp() {
        server.start()
        // 요청을 서버로 보내기 전에 IOException을 던져서 네트워크 오류를 흉내 내요
        val failing =
            Interceptor { chain ->
                if (failures.getAndDecrement() > 0) throw IOException("네트워크 오류")
                chain.proceed(chain.request())
            }
        retrofit =
            Retrofit
                .Builder()
                .baseUrl(server.url("/"))
                .client(OkHttpClient.Builder().addInterceptor(failing).build())
                .addConverterFactory(KkuNetworkJson.asConverterFactory("application/json".toMediaType()))
                .build()
    }

    @After
    fun tearDown() {
        server.close()
    }

    private fun json(body: String, code: Int = 200) =
        MockResponse
            .Builder()
            .code(code)
            .addHeader("Content-Type", "application/json")
            .body(body)
            .build()

    private fun enqueue(body: String, code: Int = 200) = server.enqueue(json(body, code))

    private fun noContent() = server.enqueue(MockResponse.Builder().code(204).build())

    private fun next(): RecordedRequest = server.takeRequest()

    private fun RecordedRequest.bodyJson(): JsonObject = KkuNetworkJson.parseToJsonElement(body!!.utf8()).jsonObject

    private fun appointments() = ServerAppointmentRepository(retrofit.create(AppointmentApi::class.java), retryWait = { waits += it })

    private fun photos() = ServerPhotoRepository(retrofit.create(PhotoApi::class.java))

    private fun feedback() = ServerFeedbackRepository(retrofit.create(FeedbackApi::class.java))

    private fun onboarding() = ServerOnboardingRepository(retrofit.create(OnboardingApi::class.java))

    private val startsAt = OffsetDateTime.parse("2026-12-06T11:30:00+09:00")

    // --- 약속 ---

    @Test
    fun 약속_목록은_items를_꺼내고_GET_appointments를_부른다() = runTest {
        enqueue(items(SUMMARY))

        val list = appointments().getAppointments()

        assertEquals(listOf(1L), list.map { it.id })
        assertNull(list.single().place)
        val request = next()
        assertEquals("GET", request.method)
        assertEquals("/appointments", request.url.encodedPath)
    }

    @Test
    fun 약속_상세_생성_수정의_경로와_본문이_서버와_같다() = runTest {
        val repo = appointments()
        enqueue(DETAIL)
        assertEquals("MV4KZ8", repo.getAppointment(1).inviteCode)
        next().let {
            assertEquals("GET", it.method)
            assertEquals("/appointments/1", it.url.encodedPath)
        }

        enqueue(DETAIL, 201)
        repo.createAppointment(CreateAppointmentRequest("브런치", startsAt, "성수"))
        next().let {
            assertEquals("POST", it.method)
            assertEquals("/appointments", it.url.encodedPath)
            val body = it.bodyJson()
            assertEquals("브런치", body.getValue("title").jsonPrimitive.content)
            assertEquals("2026-12-06T11:30:00+09:00", body.getValue("starts_at").jsonPrimitive.content)
            assertEquals("성수", body.getValue("place").jsonPrimitive.content)
        }

        enqueue(DETAIL)
        repo.updateAppointment(1, UpdateAppointmentRequest("바꾼 이름", startsAt, null))
        next().let {
            assertEquals("PATCH", it.method)
            assertEquals("/appointments/1", it.url.encodedPath)
            assertEquals("바꾼 이름", it.bodyJson().getValue("title").jsonPrimitive.content)
        }
    }

    @Test
    fun 취소_거절은_204를_받고_참여_레벨_제출_마감의_경로가_서버와_같다() = runTest {
        val repo = appointments()

        noContent()
        repo.cancelAppointment(1)
        next().let {
            assertEquals("POST", it.method)
            assertEquals("/appointments/1/cancel", it.url.encodedPath)
        }

        noContent()
        repo.declineAppointment(2)
        next().let {
            assertEquals("POST", it.method)
            assertEquals("/appointments/2/decline", it.url.encodedPath)
        }

        enqueue(DETAIL)
        repo.joinAppointment("MV4KZ8")
        next().let {
            assertEquals("POST", it.method)
            assertEquals("/appointments/join", it.url.encodedPath)
            assertEquals("MV4KZ8", it.bodyJson().getValue("invite_code").jsonPrimitive.content)
        }

        enqueue(DETAIL)
        repo.submitMyLevel(1, 4)
        next().let {
            assertEquals("PUT", it.method)
            assertEquals("/appointments/1/my-level", it.url.encodedPath)
            assertEquals(4, it.bodyJson().getValue("level").jsonPrimitive.int)
        }

        enqueue(DETAIL)
        repo.closeAppointment(1)
        next().let {
            assertEquals("POST", it.method)
            assertEquals("/appointments/1/close", it.url.encodedPath)
        }
    }

    @Test
    fun 초대_미리보기와_결과를_읽는다() = runTest {
        val repo = appointments()
        enqueue(
            """{"id":9,"title":"모임","starts_at":"2026-12-06T11:30:00+09:00","status":"collecting",
            |"participant_count":2,"my_status":"joined","unknown_field":1}""".trimMargin(),
        )
        assertEquals(9L, repo.getInvite("MV4KZ8").id)
        next().let {
            assertEquals("GET", it.method)
            assertEquals("/appointments/invites/MV4KZ8", it.url.encodedPath)
        }

        enqueue("""{"result_level":3,"participant_count":2}""")
        assertEquals(3, repo.getResult(1).resultLevel)
        next().let {
            assertEquals("GET", it.method)
            assertEquals("/appointments/1/result", it.url.encodedPath)
        }
    }

    // --- 다시 시도 ---

    @Test
    fun 네트워크_오류_뒤_성공하면_다시_시도하고_대기는_200_400이다() = runTest {
        failures.set(2)
        enqueue(items(SUMMARY))

        val list = appointments().getAppointments()

        assertEquals(1, list.size)
        assertEquals(listOf(200L, 400L), waits)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun 세_번_다시_시도한_뒤에도_실패하면_포기한다() = runTest {
        failures.set(100)

        try {
            appointments().getAppointment(1)
            fail("IOException이 와야 해요")
        } catch (e: IOException) {
            assertEquals("네트워크 오류", e.message)
        }

        // 처음 1번 + 다시 시도 3번
        assertEquals(4, 100 - failures.get())
        assertEquals(listOf(200L, 400L, 800L), waits)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun HTTP_오류_응답은_다시_시도하지_않는다() = runTest {
        enqueue("""{"error":{"code":"INTERNAL","message":"서버 오류"}}""", 500)

        try {
            appointments().getResult(1)
            fail("HttpException이 와야 해요")
        } catch (e: HttpException) {
            assertEquals(500, e.code())
        }

        assertEquals(1, server.requestCount)
        assertTrue(waits.isEmpty())
    }

    @Test
    fun 변경_요청은_네트워크_오류에도_다시_시도하지_않는다() = runTest {
        failures.set(1)

        try {
            appointments().closeAppointment(1)
            fail("IOException이 와야 해요")
        } catch (_: IOException) {
        }

        assertTrue(waits.isEmpty())
        assertEquals(0, server.requestCount)
    }

    // --- 사진 ---

    @Test
    fun 사진_전체_목록은_level_쿼리가_없고_레벨을_주면_붙는다() = runTest {
        val repo = photos()
        enqueue(items(photoJson(2, 2, 1), photoJson(1, 1, 1)))
        val all = repo.refresh()
        assertEquals(listOf(1L, 2L), all.map { it.id })
        next().let {
            assertEquals("GET", it.method)
            assertEquals("/photos", it.url.encodedPath)
            assertNull(it.url.queryParameter("level"))
        }

        enqueue(items(photoJson(3, 3, 1)))
        repo.refresh(3)
        assertEquals("3", next().url.queryParameter("level"))
    }

    @Test
    fun 사진_올리기는_multipart_file_파트가_고정이고_slot이_없으면_보내지_않는다() = runTest {
        enqueue(photoJson(7, 3, 1), 201)
        enqueue(items(photoJson(7, 3, 1)))

        val uploaded = photos().upload(3, PhotoFile("JPEGDATA".toByteArray(), "image/png"))

        assertEquals(7L, uploaded.id)
        val upload = next()
        assertEquals("POST", upload.method)
        assertEquals("/photos", upload.url.encodedPath)
        assertTrue(upload.headers["Content-Type"]!!.startsWith("multipart/form-data"))
        val body = upload.body!!.utf8()
        assertTrue(body, body.contains("""name="level""""))
        assertTrue(body.contains("\r\n\r\n3\r\n"))
        assertFalse(body.contains("""name="slot""""))
        assertTrue(body.contains("""name="file"; filename="photo.jpg""""))
        // 넘긴 mimeType과 상관없이 image/jpeg로 고정이에요
        assertTrue(body.contains("Content-Type: image/jpeg"))
        assertTrue(body.contains("JPEGDATA"))
        // 올린 레벨 하나만 다시 불러와요
        val reload = next()
        assertEquals("/photos", reload.url.encodedPath)
        assertEquals("3", reload.url.queryParameter("level"))
        assertEquals(2, server.requestCount)
    }

    @Test
    fun 칸을_골라_올리면_slot_필드를_보낸다() = runTest {
        enqueue(photoJson(7, 2, 3), 201)
        enqueue(items(photoJson(7, 2, 3)))

        photos().upload(2, PhotoFile("X".toByteArray()), slot = 3)

        val body = next().body!!.utf8()
        assertTrue(body.contains("""name="slot""""))
        assertTrue(body.contains("\r\n\r\n3\r\n"))
    }

    @Test
    fun 사진_파일_교체는_PUT_file이고_multipart_file_파트만_있다() = runTest {
        enqueue(photoJson(5, 2, 1))
        enqueue(items(photoJson(5, 2, 1)))

        photos().replaceFile(5, PhotoFile("NEWDATA".toByteArray()))

        val request = next()
        assertEquals("PUT", request.method)
        assertEquals("/photos/5/file", request.url.encodedPath)
        val body = request.body!!.utf8()
        assertTrue(body.contains("""name="file"; filename="photo.jpg""""))
        assertTrue(body.contains("Content-Type: image/jpeg"))
        assertTrue(body.contains("NEWDATA"))
        assertFalse(body.contains("""name="level""""))
        assertEquals("2", next().url.queryParameter("level"))
    }

    @Test
    fun 사진_옮기기와_지우기의_경로와_본문이_서버와_같다() = runTest {
        val repo = photos()
        // 옮기기 전에 불러온 적이 없어서 떠난 레벨을 몰라 전체를 다시 불러와요
        enqueue(photoJson(5, 4, 1))
        enqueue(items(photoJson(5, 4, 1)))
        repo.move(5, level = 4)
        next().let {
            assertEquals("PATCH", it.method)
            assertEquals("/photos/5", it.url.encodedPath)
            val body = it.bodyJson()
            assertEquals(4, body.getValue("level").jsonPrimitive.int)
            assertFalse(body.containsKey("slot"))
        }
        assertNull(next().url.queryParameter("level"))

        noContent()
        enqueue(items())
        repo.delete(5)
        next().let {
            assertEquals("DELETE", it.method)
            assertEquals("/photos/5", it.url.encodedPath)
        }
    }

    @Test
    fun 올린_뒤_다시_불러오기가_실패해도_올리기는_성공이다() = runTest {
        enqueue(photoJson(7, 3, 1), 201)
        enqueue("""{"error":{"code":"X"}}""", 500)

        val photo = photos().upload(3, PhotoFile("A".toByteArray()))

        assertEquals(7L, photo.id)
    }

    // --- 피드백 ---

    @Test
    fun 피드백_대기_목록과_제출의_경로와_본문이_서버와_같다() = runTest {
        val repo = feedback()
        val pending =
            """{"appointment_id":4,"title":"저녁","starts_at":"2026-11-30T19:00:00+09:00","status":"resulted",
            |"my_level":3,"other_nicknames":["민수"]}""".trimMargin()
        enqueue(items(pending))
        assertEquals(listOf("민수"), repo.refreshPending().single().otherNicknames)
        next().let {
            assertEquals("GET", it.method)
            assertEquals("/feedback/pending", it.url.encodedPath)
        }

        enqueue("""{"appointment_id":4,"answer":"more","created_at":"2026-12-01T10:00:00+09:00"}""", 201)
        enqueue(items())
        repo.submit(4, FeedbackAnswer.MORE)
        next().let {
            assertEquals("POST", it.method)
            assertEquals("/feedback", it.url.encodedPath)
            val body = it.bodyJson()
            assertEquals(4, body.getValue("appointment_id").jsonPrimitive.int)
            assertEquals("more", body.getValue("answer").jsonPrimitive.content)
        }
        // 제출하면 대기 목록을 다시 불러와 상태에 반영해요
        assertEquals("/feedback/pending", next().url.encodedPath)
        assertEquals(emptyList<Any>(), repo.pending.value)
    }

    // --- 온보딩 ---

    @Test
    fun 온보딩_네_호출의_경로와_본문이_서버와_같다() = runTest {
        val repo = onboarding()

        enqueue("""{"id":1,"nickname":"꾸","login_type":"kakao","onboarded":false,"terms_agreed":true}""")
        repo.updateMe(UpdateMeRequest(nickname = "꾸", termsAgreed = true))
        next().let {
            assertEquals("PATCH", it.method)
            assertEquals("/users/me", it.url.encodedPath)
            val body = it.bodyJson()
            assertEquals("꾸", body.getValue("nickname").jsonPrimitive.content)
            assertEquals(JsonPrimitive(true), body.getValue("terms_agreed"))
        }

        enqueue(
            """{"items":[{"id":1,"image_url":"/onboarding/outfits/1/image","tags":["캐주얼"],"display_order":1}],
            |"level_labels":[{"level":1,"label":"입문"}]}""".trimMargin(),
        )
        val outfits = repo.getOutfits()
        assertEquals(1, outfits.items.size)
        assertEquals("입문", outfits.levelLabels.single().label)
        next().let {
            assertEquals("GET", it.method)
            assertEquals("/onboarding/outfits", it.url.encodedPath)
        }

        enqueue("""{"mean_offset":0.5}""")
        repo.submitRatings(listOf(RatingItem(1, 4), RatingItem(2, 2)))
        next().let {
            assertEquals("PUT", it.method)
            assertEquals("/onboarding/ratings", it.url.encodedPath)
            val ratings = it.bodyJson().getValue("ratings").toString()
            assertEquals("""[{"outfit_id":1,"score":4},{"outfit_id":2,"score":2}]""", ratings)
        }

        enqueue(items("""{"level":3,"image_url":"/onboarding/outfits/2/image"}"""))
        assertEquals(3, repo.getLevelOutfits().single().level)
        next().let {
            assertEquals("GET", it.method)
            assertEquals("/onboarding/level-outfits", it.url.encodedPath)
        }
    }
}
