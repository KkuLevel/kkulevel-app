package com.kkulevel.kkulevel.feature.appointment

import com.kkulevel.kkulevel.MainDispatcherRule
import com.kkulevel.kkulevel.data.fake.FakeApiException
import com.kkulevel.kkulevel.data.fake.FakeAppointmentRepository
import com.kkulevel.kkulevel.data.fake.FakePhotoRepository
import com.kkulevel.kkulevel.data.model.AppointmentDetail
import com.kkulevel.kkulevel.data.model.AppointmentStatus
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
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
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
private const val NOT_SUBMITTED = 1L // 토요일 성수 브런치: 내가 아직 안 냄
private const val SUBMITTED = 2L // 동아리 회식: 내가 3으로 냄
private const val RESULTED = 3L // 을지로 저녁
private const val CANCELLED = 5L

class LevelInputViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val outfits = Outfits(mapOf(3 to "/outfits/3.jpg", 5 to "/outfits/5.jpg"))

    private fun viewModel(
        appointments: AppointmentRepository = FakeAppointmentRepository(Now),
        photos: PhotoRepository = FakePhotoRepository(Now),
        onboarding: OnboardingRepository = outfits,
    ) = LevelInputViewModel(appointments, photos, onboarding)

    @Test
    fun `처음에는 레벨을 고르기 전이라 제출할 수 없다`() {
        val viewModel = viewModel()

        viewModel.load(NOT_SUBMITTED)

        val state = viewModel.uiState.value
        assertEquals("토요일 성수 브런치", state.appointment?.title)
        assertNull(state.level)
        assertFalse(state.canSubmit)
        assertFalse(state.mySubmitted)
        assertTrue(state.editable)
        assertEquals(mapOf(3 to "/outfits/3.jpg", 5 to "/outfits/5.jpg"), state.outfitPaths)
    }

    @Test
    fun `슬라이더를 움직이면 그 레벨의 내 사진이 보이고 사진이 없는 레벨은 기준 착장이 보인다`() {
        val viewModel = viewModel()
        viewModel.load(NOT_SUBMITTED)

        viewModel.onLevelChange(3)
        val withPhoto = viewModel.uiState.value
        assertTrue(withPhoto.photoPath!!.startsWith("/photos/"))
        assertNull(withPhoto.outfitPath)
        assertTrue(withPhoto.canSubmit)

        // 가짜 사진 저장소는 Lv 5 사진이 없어요
        viewModel.onLevelChange(5)
        val withOutfit = viewModel.uiState.value
        assertNull(withOutfit.photoPath)
        assertEquals("/outfits/5.jpg", withOutfit.outfitPath)
    }

    @Test
    fun `내 사진을 확인하기 전에는 기준 착장을 보여 주지 않는다`() {
        val photos = GatedPhotos()
        val viewModel = viewModel(photos = photos)
        viewModel.load(NOT_SUBMITTED)

        viewModel.onLevelChange(3)
        assertNull(viewModel.uiState.value.outfitPath)

        photos.finish(3, "/photos/7/image")
        assertEquals("/photos/7/image", viewModel.uiState.value.photoPath)
        assertNull(viewModel.uiState.value.outfitPath)

        // 사진도 기준 착장도 없는 레벨은 빈 카드예요
        viewModel.onLevelChange(4)
        photos.finish(4, null)
        assertNull(viewModel.uiState.value.photoPath)
        assertNull(viewModel.uiState.value.outfitPath)
    }

    @Test
    fun `사진을 받지 못한 레벨은 사진이 없는 것으로 보고 다시 부르지 않는다`() {
        val photos = GatedPhotos(failure = FakeApiException(503, "NETWORK_ERROR"))
        val viewModel = viewModel(photos = photos)
        viewModel.load(NOT_SUBMITTED)

        viewModel.onLevelChange(5)
        viewModel.onLevelChange(4)
        viewModel.onLevelChange(5)

        assertEquals(listOf(5, 4), photos.requests)
        assertEquals("/outfits/5.jpg", viewModel.uiState.value.outfitPath)
    }

    @Test
    fun `제출하면 05-B로 가고 넘어가는 동안 다시 제출하지 않는다`() = runTest {
        val appointments = FakeAppointmentRepository(Now)
        val viewModel = viewModel(appointments)
        viewModel.load(NOT_SUBMITTED)
        viewModel.onLevelChange(4)

        viewModel.submit()

        val state = viewModel.uiState.value
        assertTrue(state.submitted)
        assertTrue(state.submitting)
        assertFalse(state.canSubmit)
        assertEquals(4, appointments.getAppointment(NOT_SUBMITTED).myLevel)
        viewModel.onLevelChange(2)
        assertEquals(4, viewModel.uiState.value.level)
    }

    @Test
    fun `이미 낸 약속은 내 레벨을 채워 보여 주고 고칠 수 있다`() = runTest {
        val appointments = FakeAppointmentRepository(Now)
        val viewModel = viewModel(appointments)

        viewModel.load(SUBMITTED)
        assertEquals(3, viewModel.uiState.value.level)
        assertTrue(viewModel.uiState.value.mySubmitted)
        assertTrue(viewModel.uiState.value.photoPath != null)

        viewModel.onLevelChange(2)
        viewModel.submit()

        assertTrue(viewModel.uiState.value.submitted)
        assertEquals(2, appointments.getAppointment(SUBMITTED).myLevel)
    }

    @Test
    fun `결과가 나오거나 취소된 약속은 고르지도 내지도 못한다`() {
        for (id in listOf(RESULTED, CANCELLED)) {
            val appointments = CountingSubmits(FakeAppointmentRepository(Now))
            val viewModel = viewModel(appointments)
            viewModel.load(id)

            viewModel.onLevelChange(2)
            viewModel.submit()

            val state = viewModel.uiState.value
            assertFalse("$id", state.editable)
            assertTrue("$id", state.notice != null)
            assertEquals("$id", 0, appointments.submits)
            assertEquals("$id", id == RESULTED, state.canOpenResult)
        }
    }

    @Test
    fun `내는 사이 결과가 나왔으면 문구를 보여 주고 다시 불러 입력을 막는다`() {
        val appointments = CountingSubmits(
            FakeAppointmentRepository(Now),
            failure = FakeApiException(409, "APPOINTMENT_NOT_COLLECTING"),
            afterFailure = { it.copy(status = AppointmentStatus.RESULTED) },
        )
        val viewModel = viewModel(appointments)
        viewModel.load(NOT_SUBMITTED)
        viewModel.onLevelChange(3)

        viewModel.submit()

        val state = viewModel.uiState.value
        assertEquals("레벨을 받는 중인 약속이 아니에요", state.message)
        assertEquals(AppointmentStatus.RESULTED, state.appointment?.status)
        assertFalse(state.submitting)
        assertFalse(state.submitted)
        assertFalse(state.editable)
        assertTrue(state.canOpenResult)
        // 고르던 3은 내지 못했으니 낸 값처럼 보여 주지 않아요
        assertNull(state.level)
        viewModel.onMessageShown()
        assertNull(viewModel.uiState.value.message)
    }

    @Test
    fun `고치는 사이 결과가 나왔으면 고르던 값 대신 낸 레벨을 보여 준다`() {
        val appointments = CountingSubmits(
            FakeAppointmentRepository(Now),
            failure = FakeApiException(409, "APPOINTMENT_NOT_COLLECTING"),
            afterFailure = { it.copy(status = AppointmentStatus.RESULTED) },
        )
        val viewModel = viewModel(appointments)
        viewModel.load(SUBMITTED)
        viewModel.onLevelChange(5)
        assertEquals(5, viewModel.uiState.value.level)

        viewModel.submit()

        assertEquals(3, viewModel.uiState.value.level)
    }

    @Test
    fun `약속을 불러오지 못하면 오류를 보여 주고 다시 불러올 수 있다`() {
        val appointments = CountingSubmits(FakeAppointmentRepository(Now), loadFailures = 1)
        val viewModel = viewModel(appointments)

        viewModel.load(NOT_SUBMITTED)
        assertEquals("인터넷 연결을 확인해 주세요", viewModel.uiState.value.loadError)
        assertNull(viewModel.uiState.value.appointment)

        viewModel.retry()
        assertNull(viewModel.uiState.value.loadError)
        assertEquals(NOT_SUBMITTED, viewModel.uiState.value.appointment?.id)
    }

    @Test
    fun `다시 불러오다 실패해도 보던 화면과 고른 레벨은 그대로 둔다`() {
        val appointments = CountingSubmits(FakeAppointmentRepository(Now))
        val viewModel = viewModel(appointments)
        viewModel.load(NOT_SUBMITTED)
        viewModel.onLevelChange(4)

        appointments.loadFailures = 1
        viewModel.load(NOT_SUBMITTED)

        val state = viewModel.uiState.value
        assertNull(state.loadError)
        assertEquals(4, state.level)
        assertEquals(NOT_SUBMITTED, state.appointment?.id)
    }

    @Test
    fun `기준 착장을 받지 못하면 빈 카드로 보여 준다`() {
        val viewModel = viewModel(onboarding = Outfits(failure = FakeApiException(503, "NETWORK_ERROR")))
        viewModel.load(NOT_SUBMITTED)

        viewModel.onLevelChange(5)

        assertEquals(emptyMap<Int, String>(), viewModel.uiState.value.outfitPaths)
        assertNull(viewModel.uiState.value.photoPath)
        assertNull(viewModel.uiState.value.outfitPath)
    }
}

/** 레벨 → 기준 착장. [failure]가 있으면 받지 못해요. */
private class Outfits(
    private val byLevel: Map<Int, String> = emptyMap(),
    private val failure: Exception? = null,
) : OnboardingRepository {
    override suspend fun getLevelOutfits(): List<LevelOutfit> {
        failure?.let { throw it }
        return byLevel.map { (level, path) -> LevelOutfit(level, path) }
    }

    override suspend fun updateMe(request: UpdateMeRequest): MeResponse = unused()

    override suspend fun getOutfits(): OutfitsResponse = unused()

    override suspend fun submitRatings(ratings: List<RatingItem>): SubmitRatingsResponse = unused()
}

/** 부를 때까지 기다리는 사진 저장소. [failure]가 있으면 바로 실패해요. */
private class GatedPhotos(private val failure: Exception? = null) : PhotoRepository {
    private val state = MutableStateFlow(emptyMap<Int, List<LevelPhoto>>())
    private val gates = mutableMapOf<Int, CompletableDeferred<String?>>()
    val requests = mutableListOf<Int>()

    override val photosByLevel: StateFlow<Map<Int, List<LevelPhoto>>> = state

    override suspend fun refresh(level: Int?): List<LevelPhoto> {
        requests += level!!
        failure?.let { throw it }
        val path = gates.getOrPut(level) { CompletableDeferred() }.await()
        val photos = listOfNotNull(path?.let { LevelPhoto(7, level, 1, it, it, java.time.OffsetDateTime.now(Now)) })
        state.update { it + (level to photos) }
        return photos
    }

    fun finish(level: Int, path: String?) {
        gates.getOrPut(level) { CompletableDeferred() }.complete(path)
    }

    override suspend fun clearAccountState() = Unit

    override suspend fun upload(level: Int, file: PhotoFile, slot: Int?): LevelPhoto = unused()

    override suspend fun move(id: Long, level: Int?, slot: Int?): LevelPhoto = unused()

    override suspend fun replaceFile(id: Long, file: PhotoFile): LevelPhoto = unused()

    override suspend fun delete(id: Long) = unused()
}

/** 제출 수를 세고, 필요하면 약속 조회나 제출을 실패시키는 저장소 */
private class CountingSubmits(
    private val delegate: AppointmentRepository,
    private val failure: Exception? = null,
    private val afterFailure: ((AppointmentDetail) -> AppointmentDetail)? = null,
    var loadFailures: Int = 0,
) : AppointmentRepository by delegate {
    var submits = 0
    private var failed = false

    override suspend fun getAppointment(id: Long): AppointmentDetail {
        if (loadFailures > 0) {
            loadFailures--
            throw FakeApiException(503, "NETWORK_ERROR")
        }
        val detail = delegate.getAppointment(id)
        return if (failed && afterFailure != null) afterFailure.invoke(detail) else detail
    }

    override suspend fun submitMyLevel(id: Long, level: Int): AppointmentDetail {
        submits++
        failure?.let {
            failed = true
            throw it
        }
        return delegate.submitMyLevel(id, level)
    }
}

private fun unused(): Nothing = error("05는 부르지 않아요")
