package com.kkulevel.kkulevel.feature.appointment

import com.kkulevel.kkulevel.MainDispatcherRule
import com.kkulevel.kkulevel.core.designsystem.KKU_NETWORK_ERROR
import com.kkulevel.kkulevel.core.network.KkuApiException
import com.kkulevel.kkulevel.data.fake.FakeAppointmentRepository
import com.kkulevel.kkulevel.data.model.AppointmentDetail
import com.kkulevel.kkulevel.data.model.AppointmentParticipant
import com.kkulevel.kkulevel.data.model.AppointmentResult
import com.kkulevel.kkulevel.data.model.AppointmentStatus
import com.kkulevel.kkulevel.data.model.AppointmentSummary
import com.kkulevel.kkulevel.data.model.CreateAppointmentRequest
import com.kkulevel.kkulevel.data.model.InvitePreview
import com.kkulevel.kkulevel.data.model.UpdateAppointmentRequest
import com.kkulevel.kkulevel.data.repository.AppointmentRepository
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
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

private val Filled = AppointmentFormValue("  토요일 성수 브런치 ", LocalDate.of(2026, 12, 13), LocalTime.of(13, 0), "   ")

class AppointmentCreateViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    @Test
    fun `만들면 다듬은 값과 오프셋이 붙은 시각을 보내고 다음 화면으로 넘어갈 때까지 다시 누를 수 없다`() = runTest {
        val repository = RecordingAppointments()
        val viewModel = AppointmentCreateViewModel(repository, Now)
        viewModel.onFormChange(Filled)

        viewModel.submit()
        assertTrue(viewModel.uiState.value.saving)
        viewModel.submit()
        // 만드는 중에는 입력도 바뀌지 않아요
        viewModel.onFormChange(Filled.copy(title = "다른 이름"))
        repository.gate.complete(Unit)

        assertEquals(
            listOf(CreateAppointmentRequest("토요일 성수 브런치", OffsetDateTime.parse("2026-12-13T13:00+09:00"), null)),
            repository.requests,
        )
        val state = viewModel.uiState.value
        assertEquals(41L, state.createdId)
        assertTrue(state.saving)
        assertFalse(state.canSubmit)
        assertEquals(Filled, state.form)
        viewModel.submit()
        assertEquals(1, repository.requests.size)
    }

    @Test
    fun `다 채우지 않으면 보내지 않는다`() {
        val repository = RecordingAppointments().apply { gate.complete(Unit) }
        val viewModel = AppointmentCreateViewModel(repository, Now)
        viewModel.onFormChange(Filled.copy(time = null))

        viewModel.submit()

        assertTrue(repository.requests.isEmpty())
        assertFalse(viewModel.uiState.value.saving)
    }

    @Test
    fun `기준 착장 평가를 안 했으면 안내창을 띄우고 입력한 내용은 남겨 둔다`() {
        val viewModel = AppointmentCreateViewModel(FakeAppointmentRepository(Now, hasScale = false), Now)
        viewModel.onFormChange(Filled)

        viewModel.submit()

        val state = viewModel.uiState.value
        assertTrue(state.needsScale)
        assertFalse(state.saving)
        assertNull(state.createdId)
        assertNull(state.message)
        assertEquals(Filled, state.form)
        viewModel.onScaleDialogClosed()
        assertFalse(viewModel.uiState.value.needsScale)
        assertTrue(viewModel.uiState.value.canSubmit)
    }

    @Test
    fun `다른 오류는 문구로 한 번 보여 주고 다시 누를 수 있다`() {
        val repository = RecordingAppointments(failure = KkuApiException("NETWORK_ERROR", 0)).apply { gate.complete(Unit) }
        val viewModel = AppointmentCreateViewModel(repository, Now)
        viewModel.onFormChange(Filled)

        viewModel.submit()

        assertEquals(KKU_NETWORK_ERROR, viewModel.uiState.value.message)
        assertTrue(viewModel.uiState.value.canSubmit)
        viewModel.onMessageShown()
        assertNull(viewModel.uiState.value.message)
    }

    @Test
    fun `가짜 저장소에 만든 약속은 내가 만든 사람이고 참여자가 나 하나다`() = runTest {
        val repository = FakeAppointmentRepository(Now)
        val viewModel = AppointmentCreateViewModel(repository, Now)
        viewModel.onFormChange(Filled.copy(place = "성수역 3번 출구"))

        viewModel.submit()

        val id = viewModel.uiState.value.createdId!!
        val created = repository.getAppointment(id)
        assertEquals("토요일 성수 브런치", created.title)
        assertEquals("성수역 3번 출구", created.place)
        assertTrue(created.createdByMe)
        assertEquals(1, created.participantCount)
        assertEquals(LocalDate.of(2026, 12, 11), viewModel.today)
    }
}

private class RecordingAppointments(private val failure: Exception? = null) : AppointmentRepository {
    val gate = CompletableDeferred<Unit>()
    val requests = mutableListOf<CreateAppointmentRequest>()

    override suspend fun createAppointment(request: CreateAppointmentRequest): AppointmentDetail {
        requests += request
        gate.await()
        failure?.let { throw it }
        return AppointmentDetail(
            41, request.title, request.startsAt, request.place, AppointmentStatus.COLLECTING, "MV4KZ8",
            createdByMe = true, submittedCount = 0, participantCount = 1,
            participants = listOf(AppointmentParticipant(isMe = true, isCreator = true, submitted = false)),
        )
    }

    override suspend fun getAppointments(): List<AppointmentSummary> = unused()

    override suspend fun getAppointment(id: Long): AppointmentDetail = unused()

    override suspend fun updateAppointment(id: Long, request: UpdateAppointmentRequest): AppointmentDetail = unused()

    override suspend fun cancelAppointment(id: Long) = unused()

    override suspend fun getInvite(inviteCode: String): InvitePreview = unused()

    override suspend fun joinAppointment(inviteCode: String): AppointmentDetail = unused()

    override suspend fun declineAppointment(id: Long) = unused()

    override suspend fun submitMyLevel(id: Long, level: Int): AppointmentDetail = unused()

    override suspend fun closeAppointment(id: Long): AppointmentDetail = unused()

    override suspend fun getResult(id: Long): AppointmentResult = unused()

    private fun unused(): Nothing = error("04는 부르지 않아요")
}
