package com.kkulevel.kkulevel.feature.appointment

import com.kkulevel.kkulevel.MainDispatcherRule
import com.kkulevel.kkulevel.core.network.KkuApiException
import com.kkulevel.kkulevel.data.fake.FakeAppointmentRepository
import com.kkulevel.kkulevel.data.model.AppointmentDetail
import com.kkulevel.kkulevel.data.model.AppointmentStatus
import com.kkulevel.kkulevel.data.repository.AppointmentRepository
import java.time.Clock
import java.time.Instant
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

/** 가짜 약속 저장소의 약속 */
private const val NOT_SUBMITTED = 1L // 토요일 성수 브런치: 내가 아직 안 냄
private const val SUBMITTED = 2L // 동아리 회식: 나·민지·지훈이 3으로 냄, 현우는 아직
private const val RESULTED = 3L // 을지로 저녁
private const val DONE = 4L // 지난 주 홍대 카페
private const val CANCELLED = 5L

private const val DEFAULT_FOOTNOTE = "참여한 사람이 모두 입력하면 결과가 나와요. 누가 몇 점을 골랐는지는 공개되지 않아요"

class LevelWaitingViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private fun viewModel(appointments: AppointmentRepository = FakeAppointmentRepository(Now)) =
        LevelWaitingViewModel(appointments)

    @Test
    fun `낸 약속은 내가 고른 레벨과 입력 현황을 보여 주고 레벨을 고칠 수 있다`() {
        val viewModel = viewModel()

        viewModel.load(SUBMITTED)

        val state = viewModel.uiState.value
        assertFalse(state.loading)
        assertEquals("동아리 회식", state.appointment?.title)
        assertEquals(3, state.appointment?.myLevel)
        assertEquals("제출했어요", state.headline)
        assertEquals(3, state.appointment?.participants?.count { it.submitted })
        assertEquals(DEFAULT_FOOTNOTE, state.footnote)
        assertFalse(state.hasResult)
        assertTrue(state.editable)
        assertEquals("레벨 수정하기", state.editLabel)
    }

    @Test
    fun `아직 내지 않은 약속은 레벨 입력하기로 05에 갈 수 있다`() {
        val viewModel = viewModel()

        viewModel.load(NOT_SUBMITTED)

        val state = viewModel.uiState.value
        assertNull(state.appointment?.myLevel)
        assertEquals("아직 레벨을 내지 않았어요", state.headline)
        assertTrue(state.editable)
        assertEquals("레벨 입력하기", state.editLabel)
    }

    @Test
    fun `결과가 나온 약속과 끝난 약속은 결과 보기만 있고 레벨을 고칠 수 없다`() {
        for ((id, notice) in listOf(RESULTED to "결과가 나온 약속이에요", DONE to "끝난 약속이에요")) {
            val viewModel = viewModel()

            viewModel.load(id)

            val state = viewModel.uiState.value
            assertTrue("$id", state.hasResult)
            assertFalse("$id", state.editable)
            assertEquals("$id", "결과가 나왔어요", state.headline)
            assertEquals("$id", notice, state.footnote)
        }
    }

    @Test
    fun `취소된 약속은 결과도 수정도 없이 안내만 보여 준다`() {
        val viewModel = viewModel()

        viewModel.load(CANCELLED)

        val state = viewModel.uiState.value
        assertFalse(state.hasResult)
        assertFalse(state.editable)
        assertEquals("취소된 약속이에요", state.footnote)
    }

    @Test
    fun `다른 참여자가 낸 뒤 당겨서 새로고침하면 완료 수가 늘고 결과가 나왔으면 결과 보기가 된다`() {
        val appointments = ScriptedAppointments(FakeAppointmentRepository(Now))
        val viewModel = viewModel(appointments)
        viewModel.load(SUBMITTED)
        assertEquals(3, viewModel.uiState.value.appointment?.participants?.count { it.submitted })

        // 현우가 내서 모두 냈어요
        appointments.change = { detail ->
            detail.copy(
                status = AppointmentStatus.RESULTED,
                submittedCount = detail.participantCount,
                participants = detail.participants.map { it.copy(submitted = true) },
            )
        }
        viewModel.refresh()

        val state = viewModel.uiState.value
        assertEquals(4, state.appointment?.participants?.count { it.submitted })
        assertTrue(state.hasResult)
        assertFalse(state.editable)
        assertFalse(state.refreshing)
        assertEquals(2, appointments.loads)
    }

    @Test
    fun `새로고침하는 동안 표시가 돌고 그사이 다시 당겨도 한 번만 부른다`() = runTest {
        val appointments = ScriptedAppointments(FakeAppointmentRepository(Now))
        val viewModel = viewModel(appointments)
        viewModel.load(SUBMITTED)

        val gate = CompletableDeferred<Unit>()
        appointments.gate = gate
        viewModel.refresh()
        assertTrue(viewModel.uiState.value.refreshing)
        assertFalse(viewModel.uiState.value.loading)
        viewModel.refresh()
        viewModel.load(SUBMITTED)

        gate.complete(Unit)
        assertFalse(viewModel.uiState.value.refreshing)
        assertEquals(2, appointments.loads)
    }

    @Test
    fun `05에서 고치고 돌아오면 새 레벨이 보인다`() = runTest {
        val appointments = FakeAppointmentRepository(Now)
        val viewModel = viewModel(appointments)
        viewModel.load(SUBMITTED)

        appointments.submitMyLevel(SUBMITTED, 5)
        viewModel.load(SUBMITTED)

        assertEquals(5, viewModel.uiState.value.appointment?.myLevel)
    }

    @Test
    fun `약속을 불러오지 못하면 오류를 보여 주고 다시 불러올 수 있다`() {
        val appointments = ScriptedAppointments(FakeAppointmentRepository(Now), failures = 1)
        val viewModel = viewModel(appointments)

        viewModel.load(SUBMITTED)
        assertEquals("인터넷 연결을 확인해 주세요", viewModel.uiState.value.loadError)
        assertNull(viewModel.uiState.value.appointment)
        assertFalse(viewModel.uiState.value.loading)

        viewModel.retry()
        assertNull(viewModel.uiState.value.loadError)
        assertEquals(SUBMITTED, viewModel.uiState.value.appointment?.id)
    }

    @Test
    fun `당겨서 새로고침하다 실패하면 알려 주고 보던 현황은 그대로 둔다`() {
        val appointments = ScriptedAppointments(FakeAppointmentRepository(Now))
        val viewModel = viewModel(appointments)
        viewModel.load(SUBMITTED)

        appointments.failures = 1
        viewModel.refresh()

        val state = viewModel.uiState.value
        assertEquals("인터넷 연결을 확인해 주세요", state.message)
        assertNull(state.loadError)
        assertFalse(state.refreshing)
        assertEquals(SUBMITTED, state.appointment?.id)
        viewModel.onMessageShown()
        assertNull(viewModel.uiState.value.message)
    }

    @Test
    fun `화면에 다시 들어올 때 불러오지 못하면 알리지 않고 보던 현황을 그대로 둔다`() {
        val appointments = ScriptedAppointments(FakeAppointmentRepository(Now))
        val viewModel = viewModel(appointments)
        viewModel.load(SUBMITTED)

        appointments.failures = 1
        viewModel.load(SUBMITTED)

        val state = viewModel.uiState.value
        assertNull(state.message)
        assertNull(state.loadError)
        assertEquals(SUBMITTED, state.appointment?.id)
    }
}

/** 약속 조회를 실패시키거나, 멈춰 두거나, 다른 참여자가 낸 것처럼 바꿔요. */
private class ScriptedAppointments(
    private val delegate: AppointmentRepository,
    var failures: Int = 0,
) : AppointmentRepository by delegate {
    var loads = 0
    var gate: CompletableDeferred<Unit>? = null
    var change: (AppointmentDetail) -> AppointmentDetail = { it }

    override suspend fun getAppointment(id: Long): AppointmentDetail {
        loads++
        gate?.await()
        if (failures > 0) {
            failures--
            throw KkuApiException("NETWORK_ERROR", 503)
        }
        return change(delegate.getAppointment(id))
    }
}
