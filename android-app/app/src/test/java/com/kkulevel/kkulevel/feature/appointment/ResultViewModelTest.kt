package com.kkulevel.kkulevel.feature.appointment

import com.kkulevel.kkulevel.MainDispatcherRule
import com.kkulevel.kkulevel.data.fake.FakeApiException
import com.kkulevel.kkulevel.data.fake.FakeAppointmentRepository
import com.kkulevel.kkulevel.data.fake.FakePhotoRepository
import com.kkulevel.kkulevel.data.model.AppointmentDetail
import com.kkulevel.kkulevel.data.model.AppointmentResult
import com.kkulevel.kkulevel.data.model.LevelOutfit
import com.kkulevel.kkulevel.data.model.LevelPhoto
import com.kkulevel.kkulevel.data.model.MeResponse
import com.kkulevel.kkulevel.data.model.OutfitsResponse
import com.kkulevel.kkulevel.data.model.PhotoFile
import com.kkulevel.kkulevel.data.model.RatingItem
import com.kkulevel.kkulevel.data.model.SubmitRatingsResponse
import com.kkulevel.kkulevel.data.model.UpdateMeRequest
import com.kkulevel.kkulevel.data.repository.AppointmentRepository
import com.kkulevel.kkulevel.data.repository.OnboardingRepository
import com.kkulevel.kkulevel.data.repository.PhotoRepository
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** 2026-12-11 (금) 12:00, 서울 */
private val Now: Clock = Clock.fixed(Instant.parse("2026-12-11T03:00:00Z"), ZoneId.of("Asia/Seoul"))

/** 가짜 약속 저장소의 약속 */
private const val NOT_SUBMITTED = 1L // 토요일 성수 브런치: 입력받는 중, 내가 아직 안 냄
private const val SUBMITTED = 2L // 동아리 회식: 입력받는 중, 내가 냄
private const val RESULTED = 3L // 을지로 저녁: 4·4·5 → 결과 4, 3명
private const val DONE = 4L // 지난 주 홍대 카페: 2·3 → 결과 3, 2명
private const val CANCELLED = 5L

class ResultViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val outfits = ResultOutfits(mapOf(4 to "/outfits/4.jpg", 5 to "/outfits/5.jpg"))

    private fun viewModel(
        appointments: AppointmentRepository = FakeAppointmentRepository(Now),
        photos: PhotoRepository = FakePhotoRepository(Now),
        onboarding: OnboardingRepository = outfits,
    ) = ResultViewModel(appointments, photos, onboarding)

    @Test
    fun `결과가 나온 약속은 내 결과 레벨과 그 레벨의 내 사진, 계산 인원만 보여 준다`() {
        val viewModel = viewModel()

        viewModel.load(RESULTED)

        val state = viewModel.uiState.value
        assertFalse(state.loading)
        assertTrue(state.hasResult)
        assertEquals(AppointmentResult(resultLevel = 4, participantCount = 3), state.result)
        assertEquals(4, state.level)
        assertTrue(state.photoPath!!.startsWith("/photos/"))
        assertNull(state.outfitPath)
        assertFalse(state.canRegisterPhoto)
    }

    @Test
    fun `끝난 약속도 결과를 보여 준다`() {
        val viewModel = viewModel()

        viewModel.load(DONE)

        assertEquals(AppointmentResult(resultLevel = 3, participantCount = 2), viewModel.uiState.value.result)
    }

    @Test
    fun `그 레벨에 내 사진이 없으면 기준 착장과 내 사진 등록하기를 보여 준다`() {
        val viewModel = viewModel(appointments = FixedResult(FakeAppointmentRepository(Now), AppointmentResult(5, 3)))

        viewModel.load(RESULTED)

        // 가짜 사진 저장소는 Lv 5 사진이 없어요
        val state = viewModel.uiState.value
        assertNull(state.photoPath)
        assertEquals("/outfits/5.jpg", state.outfitPath)
        assertTrue(state.canRegisterPhoto)
    }

    @Test
    fun `사진을 등록하고 돌아오면 저장한 레벨만 다시 불러 그 사진을 보여 준다`() = runTest {
        val photos = CountingPhotos(FakePhotoRepository(Now))
        val viewModel = viewModel(FixedResult(FakeAppointmentRepository(Now), AppointmentResult(5, 3)), photos)
        viewModel.load(RESULTED)
        assertEquals(listOf<Int?>(5), photos.refreshes)

        // 08-D가 저장소에 올렸어요
        photos.delegate.upload(5, PhotoFile(byteArrayOf(1)))
        viewModel.onPhotoSaved(5)

        assertEquals(listOf<Int?>(5, 5), photos.refreshes)
        val state = viewModel.uiState.value
        assertTrue(state.photoPath!!.startsWith("/photos/"))
        assertNull(state.outfitPath)
        assertFalse(state.canRegisterPhoto)
    }

    @Test
    fun `내 사진을 받지 못하면 기준 착장을 보여 주고 등록 버튼은 사진이 없다고 확인된 뒤에 보여 준다`() = runTest {
        val photos = CountingPhotos(FakePhotoRepository(Now), failures = 1)
        val viewModel = viewModel(FixedResult(FakeAppointmentRepository(Now), AppointmentResult(5, 3)), photos)

        viewModel.load(RESULTED)

        val state = viewModel.uiState.value
        assertTrue(state.photoFailed)
        assertNull(state.photoPath)
        assertEquals("/outfits/5.jpg", state.outfitPath)
        assertFalse(state.canRegisterPhoto)

        // 다른 화면(08 등)이 Lv 5를 불러와 사진이 없다고 알게 됐어요
        photos.delegate.refresh(5)
        assertTrue(viewModel.uiState.value.canRegisterPhoto)
        assertEquals("/outfits/5.jpg", viewModel.uiState.value.outfitPath)
    }

    @Test
    fun `내 사진을 받지 못했으면 다시 보일 때 사진만 다시 받는다`() = runTest {
        val appointments = FixedResult(FakeAppointmentRepository(Now), AppointmentResult(5, 3))
        val photos = CountingPhotos(FakePhotoRepository(Now), failures = 1)
        val viewModel = viewModel(appointments, photos)
        viewModel.load(RESULTED)
        assertTrue(viewModel.uiState.value.photoFailed)
        assertEquals(listOf<Int?>(5), photos.refreshes)

        // 다시 보였어요 (ON_START)
        viewModel.load(RESULTED)

        val state = viewModel.uiState.value
        assertEquals(listOf<Int?>(5, 5), photos.refreshes)
        assertFalse(state.photoFailed)
        // Lv 5에는 내 사진이 없다고 확인돼서 기준 착장과 [내 사진 등록하기]를 보여 줘요
        assertTrue(state.canRegisterPhoto)
        assertEquals("/outfits/5.jpg", state.outfitPath)

        // 받은 뒤에는 다시 보여도 부르지 않아요
        viewModel.load(RESULTED)
        assertEquals(listOf<Int?>(5, 5), photos.refreshes)
    }

    @Test
    fun `내 사진을 확인하기 전에는 기준 착장을 보여 주지 않는다`() {
        val state = ResultUiState(
            result = AppointmentResult(5, 3),
            outfitPaths = mapOf(5 to "/outfits/5.jpg"),
        )

        assertNull(state.outfitPath)
        assertFalse(state.canRegisterPhoto)
    }

    @Test
    fun `레벨을 내지 않았으면 결과 레벨 없이 인원만 보여 주고 사진을 부르지 않는다`() {
        val photos = CountingPhotos(FakePhotoRepository(Now))
        val viewModel = viewModel(FixedResult(FakeAppointmentRepository(Now), AppointmentResult(null, 2)), photos)

        viewModel.load(RESULTED)

        val state = viewModel.uiState.value
        assertNull(state.level)
        assertEquals(2, state.result?.participantCount)
        assertTrue(photos.refreshes.isEmpty())
        assertFalse(state.canRegisterPhoto)
    }

    @Test
    fun `아직 결과가 없는 약속은 결과를 부르지 않고 05나 05-B로 보낸다`() {
        for ((id, submitted) in listOf(NOT_SUBMITTED to false, SUBMITTED to true)) {
            val appointments = FixedResult(FakeAppointmentRepository(Now), AppointmentResult(4, 3))
            val viewModel = viewModel(appointments)

            viewModel.load(id)

            val state = viewModel.uiState.value
            assertFalse("$id", state.hasResult)
            assertNull("$id", state.result)
            assertNull("$id", state.loadError)
            assertEquals("$id", submitted, state.mySubmitted)
            assertEquals("$id", 0, appointments.resultCalls)
        }
    }

    @Test
    fun `취소된 약속은 결과 없이 안내만 한다`() {
        val viewModel = viewModel()

        viewModel.load(CANCELLED)

        val state = viewModel.uiState.value
        assertFalse(state.hasResult)
        assertNull(state.result)
        assertNull(state.loadError)
    }

    @Test
    fun `다시 들어올 때 결과가 나왔으면 결과를 불러온다`() = runTest {
        val appointments = FakeAppointmentRepository(Now)
        val viewModel = viewModel(appointments)
        viewModel.load(NOT_SUBMITTED)
        assertFalse(viewModel.uiState.value.hasResult)

        // 내가 내고, 만든 사람인 내가 마감해서 결과가 나왔어요 (민지는 이미 냄)
        appointments.submitMyLevel(NOT_SUBMITTED, 4)
        appointments.closeAppointment(NOT_SUBMITTED)
        viewModel.load(NOT_SUBMITTED)

        assertTrue(viewModel.uiState.value.hasResult)
        assertEquals(4, viewModel.uiState.value.level)
    }

    @Test
    fun `결과를 한 번 받으면 다시 들어와도 다시 부르지 않는다`() {
        val appointments = FixedResult(FakeAppointmentRepository(Now), AppointmentResult(4, 3))
        val viewModel = viewModel(appointments)
        viewModel.load(RESULTED)

        viewModel.load(RESULTED)

        assertEquals(1, appointments.resultCalls)
        assertEquals(1, appointments.appointmentCalls)
    }

    @Test
    fun `결과를 불러오지 못하면 오류를 보여 주고 다시 불러올 수 있다`() {
        val appointments = FixedResult(FakeAppointmentRepository(Now), AppointmentResult(4, 3), resultFailures = 1)
        val viewModel = viewModel(appointments)

        viewModel.load(RESULTED)
        assertEquals("인터넷 연결을 확인해 주세요", viewModel.uiState.value.loadError)
        assertNull(viewModel.uiState.value.result)
        assertFalse(viewModel.uiState.value.loading)

        viewModel.retry()
        assertNull(viewModel.uiState.value.loadError)
        assertEquals(4, viewModel.uiState.value.level)
    }
}

/** 결과를 정해 두고, 부른 수를 세고, 필요하면 결과 조회를 실패시키는 저장소 */
private class FixedResult(
    private val delegate: AppointmentRepository,
    private val result: AppointmentResult,
    var resultFailures: Int = 0,
) : AppointmentRepository by delegate {
    var appointmentCalls = 0
    var resultCalls = 0

    override suspend fun getAppointment(id: Long): AppointmentDetail {
        appointmentCalls++
        return delegate.getAppointment(id)
    }

    override suspend fun getResult(id: Long): AppointmentResult {
        resultCalls++
        if (resultFailures > 0) {
            resultFailures--
            throw FakeApiException(503, "NETWORK_ERROR")
        }
        delegate.getResult(id)
        return result
    }
}

/** 사진을 다시 부른 레벨을 세고, 필요하면 실패시키는 저장소 */
private class CountingPhotos(
    val delegate: FakePhotoRepository,
    var failures: Int = 0,
) : PhotoRepository by delegate {
    val refreshes = mutableListOf<Int?>()

    override suspend fun refresh(level: Int?): List<LevelPhoto> {
        refreshes += level
        if (failures > 0) {
            failures--
            throw FakeApiException(503, "NETWORK_ERROR")
        }
        return delegate.refresh(level)
    }
}

/** 레벨 → 기준 착장 */
private class ResultOutfits(private val byLevel: Map<Int, String>) : OnboardingRepository {
    override suspend fun getLevelOutfits(): List<LevelOutfit> = byLevel.map { (level, path) -> LevelOutfit(level, path) }

    override suspend fun updateMe(request: UpdateMeRequest): MeResponse = unused()

    override suspend fun getOutfits(): OutfitsResponse = unused()

    override suspend fun submitRatings(ratings: List<RatingItem>): SubmitRatingsResponse = unused()
}

private fun unused(): Nothing = error("06은 부르지 않아요")
