package com.kkulevel.kkulevel.feature.appointment

import com.kkulevel.kkulevel.MainDispatcherRule
import com.kkulevel.kkulevel.data.fake.FakeApiException
import com.kkulevel.kkulevel.data.fake.FakeAppointmentRepository
import com.kkulevel.kkulevel.data.model.AppointmentDetail
import com.kkulevel.kkulevel.data.model.AppointmentResult
import com.kkulevel.kkulevel.data.model.AppointmentStatus
import com.kkulevel.kkulevel.data.model.AppointmentSummary
import com.kkulevel.kkulevel.data.model.CreateAppointmentRequest
import com.kkulevel.kkulevel.data.model.InvitePreview
import com.kkulevel.kkulevel.data.model.ParticipantStatus
import com.kkulevel.kkulevel.data.model.UpdateAppointmentRequest
import com.kkulevel.kkulevel.data.repository.AppointmentRepository
import java.time.Clock
import java.time.Instant
import java.time.OffsetDateTime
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

class AppointmentJoinViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val keeper = RecordingKeeper()

    private fun viewModel(repository: AppointmentRepository = FakeAppointmentRepository(Now)) =
        AppointmentJoinViewModel(repository, keeper)

    private fun AppointmentJoinViewModel.lookUp(code: String) {
        onCodeChange(code)
        lookUp()
    }

    @Test
    fun `코드는 영문 대문자와 숫자만 남기고 16자까지 받는다`() {
        assertEquals("ABC123", normalizeInviteCode(" abc-123 "))
        assertEquals("K7Q2MX", normalizeInviteCode("k7q2mx\n"))
        assertEquals(16, normalizeInviteCode("a".repeat(20)).length)
        assertEquals("", normalizeInviteCode("한글 코드"))
    }

    @Test
    fun `코드를 넣으면 약속을 미리 보여 주고 참여하면 참여자가 한 명 는다`() = runTest {
        val repository = FakeAppointmentRepository(Now)
        val viewModel = viewModel(repository)

        viewModel.lookUp("abc123")

        val preview = viewModel.uiState.value.preview!!
        assertEquals("ABC123", viewModel.uiState.value.code)
        assertEquals("지훈이랑 영화", preview.title)
        assertEquals(1, preview.participantCount)
        assertNull(preview.myStatus)
        assertTrue(preview.canJoin)

        viewModel.join()

        assertEquals(JoinDestination.Joined(6), viewModel.uiState.value.destination)
        assertTrue(viewModel.uiState.value.busy)
        val after = repository.getInvite("ABC123")
        assertEquals(2, after.participantCount)
        assertEquals(ParticipantStatus.JOINED, after.myStatus)
    }

    @Test
    fun `경로로 온 코드는 한 번만 바로 미리보기를 부른다`() {
        val repository = CountingInvites(invite())
        val viewModel = viewModel(repository)

        viewModel.start(" abc123")
        viewModel.start(" abc123")

        assertEquals(listOf("ABC123"), repository.lookUps)
        assertEquals("ABC123", viewModel.uiState.value.code)
        assertEquals(6L, viewModel.uiState.value.preview?.id)
    }

    @Test
    fun `없는 코드면 코드 칸에 오류를 보여 주고 고치면 지운다`() {
        val viewModel = viewModel()

        viewModel.lookUp("ZZZ999")

        assertEquals("없는 초대 코드예요", viewModel.uiState.value.codeError)
        assertNull(viewModel.uiState.value.preview)
        viewModel.onCodeChange("ZZZ99")
        assertNull(viewModel.uiState.value.codeError)
        assertTrue(keeper.keptAfterSignOut.isEmpty())
    }

    @Test
    fun `미리보기가 401이면 세션이 끝난 뒤 로그인에서 쓰도록 코드를 보관한다`() {
        val viewModel = viewModel(CountingInvites(invite(), lookUpFailure = FakeApiException(401, "UNAUTHORIZED")))

        viewModel.lookUp("abc123")

        assertEquals(listOf("ABC123"), keeper.keptAfterSignOut)
        assertTrue(keeper.kept.isEmpty())
    }

    @Test
    fun joiningPreservesInviteOn401() {
        val repository = CountingInvites(invite(), joinFailure = FakeApiException(401, "UNAUTHORIZED"))
        val viewModel = viewModel(repository)

        viewModel.lookUp("abc123")
        viewModel.join()

        assertEquals(listOf("ABC123"), keeper.keptAfterSignOut)
    }

    @Test
    fun decliningPreservesInviteOn401WithoutReloading() {
        val repository = CountingInvites(invite(), declineFailure = FakeApiException(401, "UNAUTHORIZED"))
        val viewModel = viewModel(repository)

        viewModel.lookUp("abc123")
        viewModel.decline()

        assertEquals(listOf("ABC123"), keeper.keptAfterSignOut)
        assertEquals(listOf("ABC123"), repository.lookUps)
    }

    @Test
    fun `기준 착장이 없으면 안내창을 띄우고 평가하러 갈 때만 코드를 보관한다`() {
        val viewModel = viewModel(FakeAppointmentRepository(Now, hasScale = false))
        viewModel.lookUp("ABC123")

        viewModel.join()
        assertTrue(viewModel.uiState.value.needsScale)
        assertNull(viewModel.uiState.value.destination)
        viewModel.onScaleDialogClosed()
        assertTrue(keeper.kept.isEmpty())

        viewModel.join()
        viewModel.onAssess()

        assertFalse(viewModel.uiState.value.needsScale)
        assertEquals(listOf("ABC123"), keeper.kept)
    }

    @Test
    fun `거절하면 홈으로 가고 다음 미리보기는 거절한 약속으로 보인다`() = runTest {
        val repository = FakeAppointmentRepository(Now)
        val viewModel = viewModel(repository)
        viewModel.lookUp("ABC123")

        viewModel.decline()

        assertEquals(JoinDestination.Declined, viewModel.uiState.value.destination)
        val again = repository.getInvite("ABC123")
        assertEquals(ParticipantStatus.DECLINED, again.myStatus)
        // 거절했던 약속도 다시 참여할 수 있어요
        assertTrue(again.canJoin)
    }

    @Test
    fun `이미 참여했거나 입력을 받지 않는 약속은 참여도 거절도 보내지 않는다`() {
        for (code in listOf("K7Q2MX", "ELJ23R", "HNG55C")) {
            val repository = CountingInvites(FakeAppointmentRepository(Now))
            val viewModel = viewModel(repository)
            viewModel.lookUp(code)

            assertFalse(code, viewModel.uiState.value.preview!!.canJoin)
            viewModel.join()
            viewModel.decline()

            assertTrue(code, repository.joins.isEmpty() && repository.declines.isEmpty())
            assertNull(code, viewModel.uiState.value.destination)
        }
    }

    @Test
    fun `참여 중 결과가 나왔으면 문구를 보여 주고 미리보기를 다시 불러 참여를 막는다`() {
        val repository = CountingInvites(invite(), joinFailure = FakeApiException(409, "APPOINTMENT_NOT_COLLECTING"))
        val viewModel = viewModel(repository)
        viewModel.lookUp("ABC123")
        repository.preview = invite(status = AppointmentStatus.RESULTED)

        viewModel.join()

        val state = viewModel.uiState.value
        assertEquals("레벨을 받는 중인 약속이 아니에요", state.message)
        assertEquals(AppointmentStatus.RESULTED, state.preview?.status)
        assertFalse(state.preview!!.canJoin)
        assertFalse(state.busy)
        viewModel.onMessageShown()
        assertNull(viewModel.uiState.value.message)
    }

    @Test
    fun `미리보기를 띄운 뒤에는 코드를 바꿀 수 없다`() {
        val viewModel = viewModel()
        viewModel.lookUp("ABC123")

        viewModel.onCodeChange("K7Q2MX")

        assertEquals("ABC123", viewModel.uiState.value.code)
    }
}

private fun invite(status: AppointmentStatus = AppointmentStatus.COLLECTING, myStatus: ParticipantStatus? = null) =
    InvitePreview(6, "지훈이랑 영화", OffsetDateTime.parse("2026-12-13T15:00+09:00"), "용산 CGV", status, 1, myStatus)

private class RecordingKeeper : InviteCodeKeeper {
    val kept = mutableListOf<String>()
    val keptAfterSignOut = mutableListOf<String>()

    override fun keep(code: String) {
        kept += code
    }

    override fun keepAfterSignOut(code: String) {
        keptAfterSignOut += code
    }
}

/** 부른 요청을 세는 저장소. [delegate]가 없으면 [preview]를 돌려줘요. */
private class CountingInvites(
    var preview: InvitePreview,
    private val delegate: AppointmentRepository? = null,
    private val lookUpFailure: Exception? = null,
    private val joinFailure: Exception? = null,
    private val declineFailure: Exception? = null,
) : AppointmentRepository {
    constructor(delegate: AppointmentRepository) : this(invite(), delegate)

    val lookUps = mutableListOf<String>()
    val joins = mutableListOf<String>()
    val declines = mutableListOf<Long>()

    override suspend fun getInvite(inviteCode: String): InvitePreview {
        lookUps += inviteCode
        lookUpFailure?.let { throw it }
        return delegate?.getInvite(inviteCode) ?: preview
    }

    override suspend fun joinAppointment(inviteCode: String): AppointmentDetail {
        joins += inviteCode
        joinFailure?.let { throw it }
        return delegate?.joinAppointment(inviteCode) ?: error("참여 응답이 없어요")
    }

    override suspend fun declineAppointment(id: Long) {
        declines += id
        declineFailure?.let { throw it }
        delegate?.declineAppointment(id)
    }

    override suspend fun getAppointments(): List<AppointmentSummary> = unused()

    override suspend fun getAppointment(id: Long): AppointmentDetail = unused()

    override suspend fun createAppointment(request: CreateAppointmentRequest): AppointmentDetail = unused()

    override suspend fun updateAppointment(id: Long, request: UpdateAppointmentRequest): AppointmentDetail = unused()

    override suspend fun cancelAppointment(id: Long) = unused()

    override suspend fun submitMyLevel(id: Long, level: Int): AppointmentDetail = unused()

    override suspend fun closeAppointment(id: Long): AppointmentDetail = unused()

    override suspend fun getResult(id: Long): AppointmentResult = unused()

    private fun unused(): Nothing = error("04-B는 부르지 않아요")
}
