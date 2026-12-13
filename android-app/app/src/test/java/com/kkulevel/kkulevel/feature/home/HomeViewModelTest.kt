package com.kkulevel.kkulevel.feature.home

import com.kkulevel.kkulevel.MainDispatcherRule
import com.kkulevel.kkulevel.core.designsystem.KkuAppointmentStatus
import com.kkulevel.kkulevel.core.network.KkuApiException
import com.kkulevel.kkulevel.data.fake.FakeAppointmentRepository
import com.kkulevel.kkulevel.data.fake.FakeFeedbackRepository
import com.kkulevel.kkulevel.data.model.AppointmentDetail
import com.kkulevel.kkulevel.data.model.AppointmentResult
import com.kkulevel.kkulevel.data.model.AppointmentStatus
import com.kkulevel.kkulevel.data.model.AppointmentSummary
import com.kkulevel.kkulevel.data.model.CreateAppointmentRequest
import com.kkulevel.kkulevel.data.model.FeedbackAnswer
import com.kkulevel.kkulevel.data.model.FeedbackResponse
import com.kkulevel.kkulevel.data.model.InvitePreview
import com.kkulevel.kkulevel.data.model.PendingFeedback
import com.kkulevel.kkulevel.data.model.UpdateAppointmentRequest
import com.kkulevel.kkulevel.data.repository.AppointmentRepository
import com.kkulevel.kkulevel.data.repository.SharedStateFeedbackRepository
import com.kkulevel.kkulevel.navigation.KkuRoute
import java.time.Clock
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** 2026-12-11 (금) 12:00, 서울 */
private val Now: Clock = Clock.fixed(Instant.parse("2026-12-11T03:00:00Z"), ZoneId.of("Asia/Seoul"))

class HomeViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private fun loaded(viewModel: HomeViewModel) = viewModel.uiState.value.appointments as HomeAppointments.Loaded

    @Test
    fun `약속을 다가오는 약속과 지난 약속으로 나누고 카드마다 갈 화면을 고른다`() {
        val viewModel = HomeViewModel(FakeAppointmentRepository(Now), FakeFeedbackRepository(Now), Now)

        viewModel.load()

        val list = loaded(viewModel)
        assertEquals(listOf(1L, 2L), list.upcoming.map { it.id })
        // 지난 약속은 최근 것부터
        assertEquals(listOf(3L, 4L), list.past.map { it.id })
        assertEquals(
            HomeCard(
                1, "토요일 성수 브런치", "12.14 (월) 오전 11:30 · 성수역 3번 출구", 3,
                KkuAppointmentStatus.MyInputNeeded, 1, KkuRoute.LevelInput(1),
            ),
            list.upcoming[0],
        )
        assertEquals(
            HomeCard(
                2, "동아리 회식", "12.18 (금) 오후 7:00 · 흑석역 근처", 4,
                KkuAppointmentStatus.WaitingForOthers, 3, KkuRoute.LevelWaiting(2),
            ),
            list.upcoming[1],
        )
        // resulted와 done은 모두 06으로 가요
        assertEquals(listOf(KkuRoute.Result(3), KkuRoute.Result(4)), list.past.map { it.destination })
        assertEquals(mapOf(3L to 4, 4L to 3), viewModel.uiState.value.feedbackLevels)
        assertEquals("12.3 (목) 오후 2:00", list.past[1].schedule)
    }

    @Test
    fun `피드백을 안 남긴 가장 최근 약속을 배너로 보여 주고 07-B에서 남기면 다음 약속으로 바뀐다`() = runTest {
        val feedback = FakeFeedbackRepository(Now)
        val viewModel = HomeViewModel(FakeAppointmentRepository(Now), feedback, Now)
        viewModel.load()

        assertEquals(HomeBanner(3, "어제 '을지로 저녁' 어땠어요? 피드백 남기기"), viewModel.uiState.value.banner)

        feedback.submit(3, FeedbackAnswer.SIMILAR)
        assertEquals(mapOf(4L to 3), viewModel.uiState.value.feedbackLevels)
        assertEquals(HomeBanner(4, "12.3 (목) '지난 주 홍대 카페' 어땠어요? 피드백 남기기"), viewModel.uiState.value.banner)

        feedback.submit(4, FeedbackAnswer.MORE)
        assertNull(viewModel.uiState.value.banner)
    }

    @Test
    fun `약속이 없으면 빈 목록이다`() {
        val viewModel = HomeViewModel(StubAppointments { emptyList() }, StubFeedback { emptyList() }, Now)

        viewModel.load()

        assertTrue(loaded(viewModel).isEmpty)
        assertNull(viewModel.uiState.value.banner)
    }

    @Test
    fun `인터넷이 끊기면 연결 확인 문구를, 그 밖의 실패는 불러오지 못했다는 문구를 보여 주고 다시 시도할 수 있다`() {
        val appointments = StubAppointments { throw KkuApiException("NETWORK_ERROR", 0) }
        val viewModel = HomeViewModel(appointments, StubFeedback { emptyList() }, Now)

        viewModel.load()
        assertEquals(HomeAppointments.Error("인터넷 연결을 확인해 주세요"), viewModel.uiState.value.appointments)

        appointments.result = { throw KkuApiException("INTERNAL_ERROR", 500) }
        viewModel.load()
        assertEquals(HomeAppointments.Error("약속을 불러오지 못했어요"), viewModel.uiState.value.appointments)

        appointments.result = { listOf(summary(7, OffsetDateTime.parse("2026-12-12T10:00+09:00"))) }
        viewModel.load()
        assertEquals(listOf(7L), loaded(viewModel).upcoming.map { it.id })
    }

    @Test
    fun `대기 목록을 못 불러오면 약속 목록은 그대로 보이고 배너만 숨긴다`() {
        val feedback = StubFeedback { listOf(pending(3, OffsetDateTime.parse("2026-12-11T09:00+09:00"))) }
        val viewModel = HomeViewModel(StubAppointments { listOf(summary(3)) }, feedback, Now)
        viewModel.load()
        assertEquals(HomeBanner(3, "오늘 '약속 3' 어땠어요? 피드백 남기기"), viewModel.uiState.value.banner)

        feedback.fetch = { throw KkuApiException("NETWORK_ERROR", 0) }
        viewModel.refresh()

        assertNull(viewModel.uiState.value.banner)
        assertEquals(listOf(3L), loaded(viewModel).past.map { it.id })
    }

    @Test
    fun `보여 주던 목록은 다시 불러오다 실패해도 남겨 둔다`() {
        val appointments = StubAppointments { listOf(summary(3)) }
        val viewModel = HomeViewModel(appointments, StubFeedback { emptyList() }, Now)
        viewModel.load()

        appointments.result = { throw KkuApiException("NETWORK_ERROR", 0) }
        viewModel.refresh()

        assertEquals(listOf(3L), loaded(viewModel).past.map { it.id })
        assertFalse(viewModel.uiState.value.refreshing)
    }

    @Test
    fun `불러오는 동안 여러 번 다시 부르면 끝난 뒤 한 번만 더 부르고, 당겨서 새로고침 표시는 다 끝나면 꺼진다`() {
        val gate = CompletableDeferred<Unit>()
        val appointments = StubAppointments { listOf(summary(3)) }
        appointments.gate = gate
        val viewModel = HomeViewModel(appointments, StubFeedback { emptyList() }, Now)
        viewModel.load()
        viewModel.load()
        viewModel.load()
        assertEquals(HomeAppointments.Loading, viewModel.uiState.value.appointments)
        // 서버는 한 번에 하나씩만 불러요
        assertEquals(1, appointments.calls)

        gate.complete(Unit)
        assertEquals(2, appointments.calls)
        assertEquals(listOf(3L), loaded(viewModel).past.map { it.id })

        val next = CompletableDeferred<Unit>()
        appointments.gate = next
        viewModel.refresh()
        assertTrue(viewModel.uiState.value.refreshing)
        // 새로고침하는 동안에도 보던 목록은 그대로예요
        assertEquals(listOf(3L), loaded(viewModel).past.map { it.id })

        next.complete(Unit)
        assertFalse(viewModel.uiState.value.refreshing)
        assertEquals(3, appointments.calls)
    }

    @Test
    fun `제출 전 목록을 받아 오는 중에 홈이 다시 보이면 끝난 뒤 다시 불러 카드를 맞춘다`() {
        val gate = CompletableDeferred<Unit>()
        val upcoming = summary(7, OffsetDateTime.parse("2026-12-12T10:00+09:00"))
        val appointments = StubAppointments { emptyList() }
        // 첫 조회는 05에서 제출하기 전 목록을, 두 번째 조회는 제출한 뒤 목록을 받아요
        appointments.result = { listOf(upcoming.copy(mySubmitted = appointments.calls > 1)) }
        appointments.gate = gate
        val viewModel = HomeViewModel(appointments, StubFeedback { emptyList() }, Now)
        viewModel.load()

        // 05에서 제출하고 돌아와 홈이 다시 보였어요
        viewModel.load()
        appointments.gate = null
        gate.complete(Unit)

        assertEquals(2, appointments.calls)
        assertEquals(KkuAppointmentStatus.WaitingForOthers, loaded(viewModel).upcoming.single().status)
    }

    @Test
    fun `날짜가 바뀐 뒤 다시 불러오면 배너의 날짜 문구도 바뀐다`() {
        val clock = MovableClock(Instant.parse("2026-12-11T03:00:00Z"))
        val feedback = StubFeedback { listOf(pending(3, OffsetDateTime.parse("2026-12-11T09:00+09:00"))) }
        val viewModel = HomeViewModel(StubAppointments { listOf(summary(3)) }, feedback, clock)
        viewModel.load()
        assertEquals(HomeBanner(3, "오늘 '약속 3' 어땠어요? 피드백 남기기"), viewModel.uiState.value.banner)

        clock.instant = Instant.parse("2026-12-12T03:00:00Z")
        viewModel.load()

        assertEquals(HomeBanner(3, "어제 '약속 3' 어땠어요? 피드백 남기기"), viewModel.uiState.value.banner)
    }
}

private fun summary(
    id: Long,
    startsAt: OffsetDateTime = OffsetDateTime.parse("2026-12-10T19:00+09:00"),
) = AppointmentSummary(
    id = id,
    title = "약속 $id",
    startsAt = startsAt,
    status = AppointmentStatus.COLLECTING,
    createdByMe = true,
    mySubmitted = false,
    submittedCount = 0,
    participantCount = 2,
)

/** 서울 시간대에서 시각을 옮길 수 있는 시계 */
private class MovableClock(var instant: Instant) : Clock() {
    override fun getZone(): ZoneId = ZoneId.of("Asia/Seoul")

    override fun withZone(zone: ZoneId?): Clock = error("시간대는 서울만 써요")

    override fun instant(): Instant = instant
}

private fun pending(id: Long, startsAt: OffsetDateTime) =
    PendingFeedback(id, "약속 $id", startsAt, AppointmentStatus.RESULTED, 3, emptyList())

private class StubAppointments(var result: () -> List<AppointmentSummary>) : AppointmentRepository {
    var calls = 0
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun getAppointments(): List<AppointmentSummary> {
        calls++
        gate?.await()
        return result()
    }

    override suspend fun getAppointment(id: Long): AppointmentDetail = unused()

    override suspend fun createAppointment(request: CreateAppointmentRequest): AppointmentDetail = unused()

    override suspend fun updateAppointment(id: Long, request: UpdateAppointmentRequest): AppointmentDetail = unused()

    override suspend fun cancelAppointment(id: Long) = unused()

    override suspend fun getInvite(inviteCode: String): InvitePreview = unused()

    override suspend fun joinAppointment(inviteCode: String): AppointmentDetail = unused()

    override suspend fun declineAppointment(id: Long) = unused()

    override suspend fun submitMyLevel(id: Long, level: Int): AppointmentDetail = unused()

    override suspend fun closeAppointment(id: Long): AppointmentDetail = unused()

    override suspend fun getResult(id: Long): AppointmentResult = unused()

    private fun unused(): Nothing = error("홈은 부르지 않아요")
}

private class StubFeedback(var fetch: () -> List<PendingFeedback>) : SharedStateFeedbackRepository() {
    override suspend fun fetchPending(): List<PendingFeedback> = fetch()

    override suspend fun submitFeedback(appointmentId: Long, answer: FeedbackAnswer): FeedbackResponse =
        error("홈은 부르지 않아요")
}
