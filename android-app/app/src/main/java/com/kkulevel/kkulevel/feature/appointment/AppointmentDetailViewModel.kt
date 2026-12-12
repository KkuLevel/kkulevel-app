package com.kkulevel.kkulevel.feature.appointment

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kkulevel.kkulevel.data.model.AppointmentDetail
import com.kkulevel.kkulevel.data.model.AppointmentStatus
import com.kkulevel.kkulevel.data.model.UpdateAppointmentRequest
import com.kkulevel.kkulevel.data.repository.AppointmentRepository
import com.kkulevel.kkulevel.feature.screenRequest
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 10에서 서버에 보내는 요청. 하나가 끝나기 전에는 다른 요청을 보내지 않아요. */
enum class AppointmentDetailAction { Save, Cancel, Close }

data class AppointmentDetailUiState(
    val appointment: AppointmentDetail? = null,
    val loading: Boolean = true,
    /** 약속을 처음 불러오지 못했을 때의 문구. 한 번 불러온 뒤에는 다시 불러오다 실패해도 화면을 그대로 둬요. */
    val loadError: String? = null,
    /** 당겨서 새로고침하는 중 */
    val refreshing: Boolean = false,
    /** 수정 시트의 입력값. null이면 시트가 닫혀 있어요. */
    val editForm: AppointmentFormValue? = null,
    /** 시트를 열 때의 값. 바뀐 게 없으면 [저장]을 꺼요. */
    val editOriginal: AppointmentFormValue? = null,
    /** 수정 시트 안에 보여 줄 오류. 시트가 화면 아래 스낵바를 가려서 시트 안에 써요. */
    val editError: String? = null,
    val pending: AppointmentDetailAction? = null,
    /** 스낵바로 한 번 보여 줄 문구 */
    val message: String? = null,
    /** 결과를 냈어요. 화면이 06을 열고 [onResultOpened]를 불러요. */
    val resultReady: Boolean = false,
) {
    private val createdByMe: Boolean
        get() = appointment?.createdByMe == true

    private val status: AppointmentStatus?
        get() = appointment?.status

    /** 만든 사람만 고치고 취소할 수 있어요 (A-3). 취소된 약속은 둘 다 안 돼요. 서버도 같은 조건이에요. */
    val canEdit: Boolean
        get() = createdByMe && status != null && status != AppointmentStatus.CANCELLED

    val canCancel: Boolean
        get() = canEdit

    /** 만든 사람이고, 입력받는 중이고, 2명 이상 냈을 때 [지금 결과 보기] (C-2, #36). 서버도 같은 조건으로 막아요. */
    val canClose: Boolean
        get() = createdByMe && status == AppointmentStatus.COLLECTING && (appointment?.submittedCount ?: 0) >= 2

    /** 입력받는 중에만 초대 코드를 보여 줘요. 다른 상태에서는 그 코드로 들어올 수 없어요. */
    val showInvite: Boolean
        get() = status == AppointmentStatus.COLLECTING

    val mySubmitted: Boolean
        get() = appointment?.participants?.any { it.isMe && it.submitted } == true

    val canSave: Boolean
        get() = editForm?.ready == true && editForm != editOriginal && pending == null

    /** [지금 결과 보기] 확인창 문구. 아직 내지 않은 사람은 결과 레벨 없이 끝나요. */
    val closeMessage: String
        get() {
            val waiting = appointment?.let { it.participantCount - it.submittedCount } ?: 0
            return if (waiting > 0) {
                "아직 입력하지 않은 ${waiting}명은 결과 레벨 없이 끝나요. 이후에는 레벨을 고칠 수 없어요."
            } else {
                "이후에는 레벨을 고칠 수 없어요."
            }
        }
}

/** 10 약속 상세 */
@HiltViewModel
class AppointmentDetailViewModel internal constructor(
    private val appointments: AppointmentRepository,
    private val clock: Clock,
) : ViewModel() {
    @Inject constructor(appointments: AppointmentRepository) : this(appointments, Clock.systemDefaultZone())

    private val state = MutableStateFlow(AppointmentDetailUiState())
    val uiState: StateFlow<AppointmentDetailUiState> = state.asStateFlow()

    /** 수정 시트의 날짜 선택창이 이날부터 보여 줘요. */
    val today: LocalDate
        get() = LocalDate.now(clock)

    private var appointmentId: Long? = null
    private var loadJob: Job? = null

    /** 화면이 보일 때마다 불러요. 05에서 내고 돌아오면 입력 현황이 바뀌어 있어요. */
    fun load(id: Long) {
        appointmentId = id
        start(pullToRefresh = false)
    }

    fun retry() = start(pullToRefresh = false)

    fun refresh() = start(pullToRefresh = true)

    fun onMessageShown() = state.update { it.copy(message = null) }

    fun onResultOpened() = state.update { it.copy(resultReady = false) }

    fun startEdit() {
        state.update {
            val appointment = it.appointment
            if (!it.canEdit || appointment == null || it.pending != null) return@update it
            val form = AppointmentFormValue.of(appointment.title, appointment.startsAt, appointment.place, clock.zone)
            it.copy(editForm = form, editOriginal = form, editError = null)
        }
    }

    fun onEditChange(form: AppointmentFormValue) {
        state.update { if (it.editForm == null || it.pending != null) it else it.copy(editForm = form, editError = null) }
    }

    /** 시트를 닫아요. 저장 중에 닫아도 요청은 그대로 가고, 실패하면 스낵바로 알려요. */
    fun dismissEdit() = state.update { it.copy(editForm = null, editOriginal = null, editError = null) }

    /** `PATCH /appointments/{id}`. 장소를 비우면 보내지 않아서 서버에서 지워져요. */
    fun saveEdit() {
        val current = state.value
        val form = current.editForm ?: return
        val id = current.appointment?.id ?: return
        val startsAt = form.startsAt(clock.zone)
        if (!current.canSave || startsAt == null) return
        state.update { it.copy(pending = AppointmentDetailAction.Save, editError = null) }
        viewModelScope.launch {
            try {
                screenRequest({
                    val updated = appointments.updateAppointment(
                        id,
                        UpdateAppointmentRequest(form.trimmedTitle, startsAt, form.placeOrNull),
                    )
                    show(updated)
                    state.update { it.copy(editForm = null, editOriginal = null) }
                }) { failure ->
                    val text = appointmentErrorText(failure)
                    state.update { if (it.editForm == null) it.copy(message = text) else it.copy(editError = text) }
                    // 그사이 취소됐을 수 있어서 다시 불러요. 고칠 수 없게 됐으면 시트를 닫아요
                    start(pullToRefresh = false)
                }
            } finally {
                state.update { it.copy(pending = null) }
            }
        }
    }

    /** `POST /appointments/{id}/cancel`. 취소한 뒤에도 이 화면에 남아 "취소된 약속이에요"를 보여 줘요. */
    fun cancelAppointment() {
        val current = state.value
        val id = current.appointment?.id ?: return
        if (!current.canCancel || current.pending != null) return
        state.update { it.copy(pending = AppointmentDetailAction.Cancel) }
        viewModelScope.launch {
            try {
                screenRequest({
                    appointments.cancelAppointment(id)
                    loadJob?.cancel()
                    state.update {
                        it.copy(
                            appointment = it.appointment?.copy(status = AppointmentStatus.CANCELLED),
                            editForm = null,
                            editOriginal = null,
                            message = "약속을 취소했어요",
                        )
                    }
                }) { failure ->
                    state.update { it.copy(message = appointmentErrorText(failure)) }
                    // 이미 취소됐으면 다시 불러서 취소된 약속으로 보여 줘요
                    start(pullToRefresh = false)
                }
            } finally {
                state.update { it.copy(pending = null) }
            }
        }
    }

    /**
     * `POST /appointments/{id}/close`. 낸 사람만으로 결과를 내고 06으로 가요.
     * 평가하지 않은 참여자가 있으면(SCALE_NOT_FOUND) 그 문구만 보여 주고 02-0으로 보내지 않아요.
     */
    fun closeAppointment() {
        val current = state.value
        val id = current.appointment?.id ?: return
        if (!current.canClose || current.pending != null) return
        state.update { it.copy(pending = AppointmentDetailAction.Close) }
        viewModelScope.launch {
            try {
                screenRequest({
                    show(appointments.closeAppointment(id))
                    state.update { it.copy(resultReady = true) }
                }) { failure ->
                    state.update { it.copy(message = appointmentErrorText(failure)) }
                    // 다른 사람이 마지막으로 내서 결과가 이미 나왔으면(APPOINTMENT_NOT_COLLECTING) [결과 보기]로 바뀌어요
                    start(pullToRefresh = false)
                }
            } finally {
                state.update { it.copy(pending = null) }
            }
        }
    }

    /** 요청의 응답으로 받은 약속을 보여 줘요. 그 전에 보낸 조회가 늦게 와서 덮어쓰지 않게 멈춰요. */
    private fun show(appointment: AppointmentDetail) {
        loadJob?.cancel()
        state.update { it.copy(appointment = appointment, loading = false, refreshing = false, loadError = null) }
    }

    private fun start(pullToRefresh: Boolean) {
        val id = appointmentId ?: return
        if (loadJob?.isActive == true) return
        state.update { it.copy(loading = it.appointment == null, loadError = null, refreshing = pullToRefresh) }
        loadJob = viewModelScope.launch {
            try {
                screenRequest({
                    val appointment = appointments.getAppointment(id)
                    state.update {
                        val next = it.copy(appointment = appointment)
                        // 그사이 고칠 수 없게 됐으면(취소 등) 열려 있던 수정 시트를 닫아요
                        if (next.canEdit) next else next.copy(editForm = null, editOriginal = null, editError = null)
                    }
                }) { failure ->
                    state.update {
                        when {
                            it.appointment == null -> it.copy(loadError = appointmentErrorText(failure))
                            // 직접 당겼을 때만 알려요. 화면에 다시 들어올 때 실패하면 보던 내용을 그대로 둬요
                            pullToRefresh -> it.copy(message = appointmentErrorText(failure))
                            else -> it
                        }
                    }
                }
            } finally {
                state.update { it.copy(loading = false, refreshing = false) }
            }
        }
    }
}
