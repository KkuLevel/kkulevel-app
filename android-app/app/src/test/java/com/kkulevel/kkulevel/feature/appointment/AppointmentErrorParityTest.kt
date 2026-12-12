package com.kkulevel.kkulevel.feature.appointment

import com.kkulevel.kkulevel.MainDispatcherRule
import com.kkulevel.kkulevel.core.network.KkuApiException
import com.kkulevel.kkulevel.core.network.KkuNetworkJson
import com.kkulevel.kkulevel.data.fake.FakeAppointmentRepository
import com.kkulevel.kkulevel.data.model.CreateAppointmentRequest
import com.kkulevel.kkulevel.data.remote.AppointmentApi
import com.kkulevel.kkulevel.data.repository.AppointmentRepository
import com.kkulevel.kkulevel.data.server.ServerAppointmentRepository
import com.kkulevel.kkulevel.feature.screenRequest
import java.time.Clock
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

private val Now: Clock = Clock.fixed(Instant.parse("2026-12-11T03:00:00Z"), ZoneId.of("Asia/Seoul"))

private const val SCALE_REQUIRED_BODY = """{"error":{"code":"SCALE_REQUIRED","message":"기준 착장 평가가 필요해요"}}"""

/** 가짜 저장소와 서버 저장소의 오류가 화면에 같은 타입과 code로 오는지 확인해요. */
class AppointmentErrorParityTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val server = MockWebServer()
    private lateinit var serverRepository: AppointmentRepository

    @Before
    fun setUp() {
        server.start()
        val retrofit = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .client(OkHttpClient())
            .addConverterFactory(KkuNetworkJson.asConverterFactory("application/json".toMediaType()))
            .build()
        serverRepository = ServerAppointmentRepository(retrofit.create(AppointmentApi::class.java))
    }

    @After
    fun tearDown() {
        server.close()
    }

    private fun enqueueScaleRequired() = server.enqueue(
        MockResponse.Builder().code(409).addHeader("Content-Type", "application/json").body(SCALE_REQUIRED_BODY).build(),
    )

    private suspend fun failureOf(action: suspend () -> Unit): Exception {
        var caught: Exception? = null
        screenRequest(action) { caught = it }
        return caught!!
    }

    private val request = CreateAppointmentRequest("브런치", OffsetDateTime.parse("2026-12-13T13:00+09:00"), null)

    @Test
    fun `약속을 만들 때 SCALE_REQUIRED가 가짜와 서버에서 같은 타입과 code와 상태로 온다`() = runTest {
        enqueueScaleRequired()

        val fake = failureOf { FakeAppointmentRepository(Now, hasScale = false).createAppointment(request) }
        val real = failureOf { serverRepository.createAppointment(request) }

        assertTrue(fake is KkuApiException)
        assertTrue(real is KkuApiException)
        assertEquals("SCALE_REQUIRED", (fake as KkuApiException).code)
        assertEquals("SCALE_REQUIRED", (real as KkuApiException).code)
        assertEquals(409, fake.status)
        assertEquals(409, real.status)
    }

    @Test
    fun `참여할 때 SCALE_REQUIRED가 가짜와 서버에서 같은 code로 온다`() = runTest {
        enqueueScaleRequired()

        val fake = failureOf { FakeAppointmentRepository(Now, hasScale = false).joinAppointment("ABC123") }
        val real = failureOf { serverRepository.joinAppointment("ABC123") }

        assertEquals("SCALE_REQUIRED", (fake as KkuApiException).code)
        assertEquals("SCALE_REQUIRED", (real as KkuApiException).code)
        assertEquals(409, fake.status)
        assertEquals(409, real.status)
    }

    @Test
    fun `약속 만들기 화면은 가짜와 서버 저장소 모두에서 기준 착장 안내창을 띄운다`() = runTest {
        enqueueScaleRequired()
        val repositories = listOf(FakeAppointmentRepository(Now, hasScale = false), serverRepository)

        for (repository in repositories) {
            val viewModel = AppointmentCreateViewModel(repository, Now)
            viewModel.onFormChange(
                AppointmentFormValue("브런치", java.time.LocalDate.of(2026, 12, 13), java.time.LocalTime.of(13, 0), ""),
            )
            viewModel.submit()
            // 서버 응답은 다른 스레드에서 와서 실제 시간으로 기다려요
            withContext(Dispatchers.Default) {
                withTimeout(5_000) { while (!viewModel.uiState.value.needsScale) delay(10) }
            }
            assertTrue(viewModel.uiState.value.needsScale)
            assertEquals(null, viewModel.uiState.value.createdId)
        }
    }
}
