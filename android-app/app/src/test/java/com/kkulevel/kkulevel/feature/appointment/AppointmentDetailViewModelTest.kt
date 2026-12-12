package com.kkulevel.kkulevel.feature.appointment

import com.kkulevel.kkulevel.MainDispatcherRule
import com.kkulevel.kkulevel.core.network.KkuApiException
import com.kkulevel.kkulevel.data.fake.FakeAppointmentRepository
import com.kkulevel.kkulevel.data.model.AppointmentDetail
import com.kkulevel.kkulevel.data.model.AppointmentStatus
import com.kkulevel.kkulevel.data.model.UpdateAppointmentRequest
import com.kkulevel.kkulevel.data.repository.AppointmentRepository
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** 2026-12-11 (금) 12:00, 서울 */
private val Now: Clock = Clock.fixed(Instant.parse("2026-12-11T03:00:00Z"), ZoneId.of("Asia/Seoul"))

/** 가짜 약속 저장소의 약속 */
private const val MINE = 1L // 토요일 성수 브런치: 내가 만듦, 민지만 냄
private const val OTHERS = 2L // 동아리 회식: 민지가 만듦, 나·민지·지훈이 냄
private const val RESULTED = 3L // 을지로 저녁: 지훈이 만듦
private const val DONE = 4L // 지난 주 홍대 카페: 내가 만듦, 장소 없음
private const val CANCELLED = 5L // 내가 만듦

class AppointmentDetailViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val fake = FakeAppointmentRepository(Now)

    private fun viewModel(appointments: AppointmentRepository = fake) = AppointmentDetailViewModel(appointments, Now)

    @Test
    fun `만든 사람의 입력받는 약속은 수정·취소와 초대 코드가 있고 2명이 내기 전에는 결과를 낼 수 없다`() {
        val viewModel = viewModel()

        viewModel.load(MINE)

        val state = viewModel.uiState.value
        assertFalse(state.loading)
        assertEquals("토요일 성수 브런치", state.appointment?.title)
        assertTrue(state.canEdit)
        assertTrue(state.canCancel)
        assertTrue(state.showInvite)
        assertFalse(state.canClose)
        assertFalse(state.mySubmitted)
    }

    @Test
    fun `다른 사람이 만든 약속은 수정과 취소가 없고 3명이 냈어도 결과를 낼 수 없다`() {
        val appointments = DetailAppointments(fake)
        val viewModel = viewModel(appointments)
        viewModel.load(OTHERS)

        viewModel.startEdit()
        viewModel.cancelAppointment()
        viewModel.closeAppointment()

        val state = viewModel.uiState.value
        assertEquals(3, state.appointment?.submittedCount)
        assertFalse(state.canEdit)
        assertFalse(state.canCancel)
        assertFalse(state.canClose)
        assertTrue(state.showInvite)
        assertTrue(state.mySubmitted)
        assertNull(state.editForm)
        assertEquals(emptyList<String>(), appointments.writes)
    }

    @Test
    fun `결과가 나온 약속과 끝난 약속은 초대 코드와 결과 내기가 없고 만든 사람은 고칠 수 있다`() {
        val resulted = viewModel().apply { load(RESULTED) }.uiState.value
        assertFalse(resulted.showInvite)
        assertFalse(resulted.canClose)
        assertFalse(resulted.canEdit)

        val done = viewModel().apply { load(DONE) }.uiState.value
        assertFalse(done.showInvite)
        assertFalse(done.canClose)
        assertTrue(done.canEdit)
        assertTrue(done.canCancel)
    }

    @Test
    fun `취소된 약속은 만든 사람도 고치거나 다시 취소할 수 없다`() {
        val state = viewModel().apply { load(CANCELLED) }.uiState.value

        assertTrue(state.appointment?.createdByMe == true)
        assertFalse(state.canEdit)
        assertFalse(state.canCancel)
        assertFalse(state.showInvite)
    }

    @Test
    fun `만든 사람이 2명 이상 냈으면 지금 결과 보기로 결과를 내고 06을 연다`() = runTest {
        fake.submitMyLevel(MINE, 3)
        val viewModel = viewModel()
        viewModel.load(MINE)
        assertTrue(viewModel.uiState.value.canClose)
        assertEquals("아직 입력하지 않은 1명은 결과 레벨 없이 끝나요. 이후에는 레벨을 고칠 수 없어요.", viewModel.uiState.value.closeMessage)

        viewModel.closeAppointment()

        val state = viewModel.uiState.value
        assertTrue(state.resultReady)
        assertEquals(AppointmentStatus.RESULTED, state.appointment?.status)
        assertFalse(state.canClose)
        assertNull(state.pending)
        assertEquals(AppointmentStatus.RESULTED, fake.getAppointment(MINE).status)

        viewModel.onResultOpened()
        assertFalse(viewModel.uiState.value.resultReady)
    }

    @Test
    fun `평가하지 않은 참여자가 있으면 그 문구만 보여 주고 결과를 내지 않는다`() = runTest {
        fake.submitMyLevel(MINE, 3)
        val appointments = DetailAppointments(fake, failure = "SCALE_NOT_FOUND")
        val viewModel = viewModel(appointments)
        viewModel.load(MINE)

        viewModel.closeAppointment()

        val state = viewModel.uiState.value
        assertEquals("기준 착장 평가를 마치지 않은 참여자가 있어요", state.message)
        assertFalse(state.resultReady)
        assertEquals(AppointmentStatus.COLLECTING, state.appointment?.status)
        assertTrue(state.canClose)
        assertNull(state.pending)
    }

    @Test
    fun `결과를 내려는 사이 결과가 나왔으면 다시 불러서 결과 보기로 바뀐다`() = runTest {
        fake.submitMyLevel(MINE, 3)
        val appointments = DetailAppointments(fake, failure = "APPOINTMENT_NOT_COLLECTING")
        appointments.afterFailure = { it.copy(status = AppointmentStatus.RESULTED) }
        val viewModel = viewModel(appointments)
        viewModel.load(MINE)

        viewModel.closeAppointment()

        val state = viewModel.uiState.value
        assertEquals("레벨을 받는 중인 약속이 아니에요", state.message)
        assertEquals(AppointmentStatus.RESULTED, state.appointment?.status)
        assertFalse(state.canClose)
        assertFalse(state.resultReady)
        assertEquals(2, appointments.loads)
    }

    @Test
    fun `약속을 취소하면 이 화면에서 취소된 약속으로 바뀌고 알린다`() = runTest {
        val viewModel = viewModel()
        viewModel.load(MINE)

        viewModel.cancelAppointment()

        val state = viewModel.uiState.value
        assertEquals(AppointmentStatus.CANCELLED, state.appointment?.status)
        assertEquals("약속을 취소했어요", state.message)
        assertFalse(state.canEdit)
        assertFalse(state.canCancel)
        assertFalse(state.showInvite)
        assertEquals(AppointmentStatus.CANCELLED, fake.getAppointment(MINE).status)
    }

    @Test
    fun `이미 취소된 약속을 취소하면 다시 불러서 취소된 약속으로 보여 준다`() {
        val appointments = DetailAppointments(fake, failure = "APPOINTMENT_ALREADY_CANCELLED")
        appointments.afterFailure = { it.copy(status = AppointmentStatus.CANCELLED) }
        val viewModel = viewModel(appointments)
        viewModel.load(MINE)

        viewModel.cancelAppointment()

        val state = viewModel.uiState.value
        assertEquals("이미 취소된 약속이에요", state.message)
        assertEquals(AppointmentStatus.CANCELLED, state.appointment?.status)
        assertFalse(state.canCancel)
    }

    @Test
    fun `수정 시트는 원래 값으로 열리고 바꾼 게 없으면 저장할 수 없다`() {
        val viewModel = viewModel()
        viewModel.load(MINE)

        viewModel.startEdit()

        val form = viewModel.uiState.value.editForm
        assertEquals(AppointmentFormValue("토요일 성수 브런치", LocalDate.of(2026, 12, 14), LocalTime.of(11, 30), "성수역 3번 출구"), form)
        assertFalse(viewModel.uiState.value.canSave)

        viewModel.onEditChange(form!!.withTitle("일요일 성수 브런치"))
        assertTrue(viewModel.uiState.value.canSave)

        viewModel.onEditChange(form.withTitle(" "))
        assertFalse(viewModel.uiState.value.canSave)
    }

    @Test
    fun `장소를 비우고 저장하면 장소가 지워지고 시트가 닫힌다`() = runTest {
        val viewModel = viewModel()
        viewModel.load(MINE)
        viewModel.startEdit()
        val form = viewModel.uiState.value.editForm!!

        viewModel.onEditChange(form.withTitle(" 일요일 성수 브런치 ").withPlace("").copy(time = LocalTime.of(13, 0)))
        viewModel.saveEdit()

        val state = viewModel.uiState.value
        assertNull(state.editForm)
        assertNull(state.pending)
        assertEquals("일요일 성수 브런치", state.appointment?.title)
        assertNull(state.appointment?.place)
        val saved = fake.getAppointment(MINE)
        assertEquals("일요일 성수 브런치", saved.title)
        assertNull(saved.place)
        assertEquals("2026-12-14T13:00+09:00", saved.startsAt.toString())
    }

    @Test
    fun `저장에 실패하면 시트에 오류를 보여 주고 고친 값을 그대로 둔다`() {
        val appointments = DetailAppointments(fake, failure = "NETWORK_ERROR")
        val viewModel = viewModel(appointments)
        viewModel.load(MINE)
        viewModel.startEdit()
        val changed = viewModel.uiState.value.editForm!!.withTitle("일요일 성수 브런치")
        viewModel.onEditChange(changed)

        viewModel.saveEdit()

        val state = viewModel.uiState.value
        assertEquals("인터넷 연결을 확인해 주세요", state.editError)
        assertEquals(changed, state.editForm)
        assertNull(state.message)
        assertTrue(state.canSave)
        assertEquals("토요일 성수 브런치", state.appointment?.title)
    }

    @Test
    fun `저장하는 중에 시트를 닫았다가 실패하면 스낵바로 알린다`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val appointments = DetailAppointments(fake, failure = "NETWORK_ERROR", gate = gate)
        val viewModel = viewModel(appointments)
        viewModel.load(MINE)
        viewModel.startEdit()
        viewModel.onEditChange(viewModel.uiState.value.editForm!!.withTitle("일요일 성수 브런치"))
        viewModel.saveEdit()
        assertEquals(AppointmentDetailAction.Save, viewModel.uiState.value.pending)

        viewModel.dismissEdit()
        gate.complete(Unit)

        val state = viewModel.uiState.value
        assertNull(state.editForm)
        assertNull(state.editError)
        assertEquals("인터넷 연결을 확인해 주세요", state.message)
        assertNull(state.pending)
    }

    @Test
    fun `고치는 사이 약속이 취소됐으면 다시 불러올 때 시트를 닫는다`() {
        val appointments = DetailAppointments(fake)
        val viewModel = viewModel(appointments)
        viewModel.load(MINE)
        viewModel.startEdit()
        assertNotNull(viewModel.uiState.value.editForm)

        appointments.change = { it.copy(status = AppointmentStatus.CANCELLED) }
        viewModel.load(MINE)

        assertNull(viewModel.uiState.value.editForm)
        assertFalse(viewModel.uiState.value.canEdit)
    }

    @Test
    fun `처음 불러오지 못하면 다시 불러오기를 보여 주고 당겨서 실패할 때만 스낵바로 알린다`() {
        val appointments = DetailAppointments(fake, loadFailures = 1)
        val viewModel = viewModel(appointments)

        viewModel.load(MINE)
        assertEquals("인터넷 연결을 확인해 주세요", viewModel.uiState.value.loadError)
        assertNull(viewModel.uiState.value.appointment)

        viewModel.retry()
        assertNull(viewModel.uiState.value.loadError)
        assertEquals("토요일 성수 브런치", viewModel.uiState.value.appointment?.title)

        appointments.loadFailures = 1
        viewModel.load(MINE)
        assertNull(viewModel.uiState.value.message)

        appointments.loadFailures = 1
        viewModel.refresh()
        assertEquals("인터넷 연결을 확인해 주세요", viewModel.uiState.value.message)
        assertEquals("토요일 성수 브런치", viewModel.uiState.value.appointment?.title)
        assertFalse(viewModel.uiState.value.refreshing)
    }

    @Test
    fun `초대 문구에는 제목·일시·장소·코드가 들어가고 장소가 없으면 그 줄을 뺀다`() = runTest {
        val zone = Now.zone

        assertEquals(
            """
            [꾸레벨] '토요일 성수 브런치' 약속에 초대해요
            일시: 12.14 (월) 오전 11:30
            장소: 성수역 3번 출구
            초대 코드: K7Q2MX
            꾸레벨 앱 홈 > + > 초대 코드로 입장에서 코드를 넣어 주세요
            """.trimIndent(),
            inviteShareText(fake.getAppointment(MINE), zone),
        )
        assertEquals(
            """
            [꾸레벨] '지난 주 홍대 카페' 약속에 초대해요
            일시: 12.3 (목) 오후 2:00
            초대 코드: HDC88P
            꾸레벨 앱 홈 > + > 초대 코드로 입장에서 코드를 넣어 주세요
            """.trimIndent(),
            inviteShareText(fake.getAppointment(DONE), zone),
        )
    }
}

/** 수정·취소·결과 내기를 [failure]로 실패시키고, 조회 결과를 [change]로 바꿔요. */
private class DetailAppointments(
    private val delegate: AppointmentRepository,
    private val failure: String? = null,
    private val gate: CompletableDeferred<Unit>? = null,
    var loadFailures: Int = 0,
) : AppointmentRepository by delegate {
    var loads = 0
    var change: (AppointmentDetail) -> AppointmentDetail = { it }

    /** 실패한 뒤 서버 상태가 이렇게 바뀌어 있어요 (예: 다른 사람이 마지막으로 내서 결과가 나옴) */
    var afterFailure: ((AppointmentDetail) -> AppointmentDetail)? = null
    val writes = mutableListOf<String>()

    override suspend fun getAppointment(id: Long): AppointmentDetail {
        loads++
        if (loadFailures > 0) {
            loadFailures--
            throw KkuApiException("NETWORK_ERROR", 503)
        }
        return change(delegate.getAppointment(id))
    }

    override suspend fun updateAppointment(id: Long, request: UpdateAppointmentRequest): AppointmentDetail =
        write("update") { delegate.updateAppointment(id, request) }

    override suspend fun cancelAppointment(id: Long) = write("cancel") { delegate.cancelAppointment(id) }

    override suspend fun closeAppointment(id: Long): AppointmentDetail = write("close") { delegate.closeAppointment(id) }

    private suspend fun <T> write(name: String, block: suspend () -> T): T {
        writes += name
        gate?.await()
        failure?.let { code ->
            afterFailure?.let { change = it }
            throw KkuApiException(code, 409)
        }
        return block()
    }
}
