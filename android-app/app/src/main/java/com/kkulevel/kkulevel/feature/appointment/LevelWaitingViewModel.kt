package com.kkulevel.kkulevel.feature.appointment

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kkulevel.kkulevel.data.model.AppointmentDetail
import com.kkulevel.kkulevel.data.model.AppointmentStatus
import com.kkulevel.kkulevel.data.repository.AppointmentRepository
import com.kkulevel.kkulevel.feature.screenRequest
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LevelWaitingUiState(
    val appointment: AppointmentDetail? = null,
    val loading: Boolean = true,
    /** 약속을 처음 불러오지 못했을 때의 문구. 한 번 불러온 뒤에는 다시 불러오다 실패해도 화면을 그대로 둬요. */
    val loadError: String? = null,
    /** 당겨서 새로고침하는 중 */
    val refreshing: Boolean = false,
    /** 스낵바로 한 번 보여 줄 오류 문구 */
    val message: String? = null,
) {
    /** 결과가 나온 약속이면 [결과 보기]로 06에 가요. 홈 카드처럼 끝난 약속도 결과가 있어요. */
    val hasResult: Boolean
        get() = appointment?.status == AppointmentStatus.RESULTED || appointment?.status == AppointmentStatus.DONE

    /** 결과가 나오기 전에는 05로 돌아가 레벨을 내거나 고칠 수 있어요 (A-7). */
    val editable: Boolean
        get() = appointment?.status == AppointmentStatus.COLLECTING

    val headline: String
        get() = when {
            hasResult -> "결과가 나왔어요"
            appointment?.myLevel == null -> "아직 레벨을 내지 않았어요"
            else -> "제출했어요"
        }

    /** 입력을 받지 않는 약속이면 그 안내를, 받는 중이면 결과가 나오는 때를 알려 줘요. */
    val footnote: String
        get() = appointment?.let { closedNotice(it.status) }
            ?: "참여한 사람이 모두 입력하면 결과가 나와요. 누가 몇 점을 골랐는지는 공개되지 않아요"

    val editLabel: String
        get() = if (appointment?.myLevel == null) "레벨 입력하기" else "레벨 수정하기"
}

/** 05-B 제출 후 대기 */
@HiltViewModel
class LevelWaitingViewModel @Inject constructor(
    private val appointments: AppointmentRepository,
) : ViewModel() {
    private val state = MutableStateFlow(LevelWaitingUiState())
    val uiState: StateFlow<LevelWaitingUiState> = state.asStateFlow()

    private var appointmentId: Long? = null
    private var loadJob: Job? = null

    /** 화면이 보일 때마다 불러요. 05에서 고치고 돌아오면 새 레벨이 보여요. */
    fun load(id: Long) {
        appointmentId = id
        start(pullToRefresh = false)
    }

    fun retry() = start(pullToRefresh = false)

    /** 당겨서 새로고침. `GET /appointments/{id}`로 입력 현황을 다시 받아요. */
    fun refresh() = start(pullToRefresh = true)

    fun onMessageShown() = state.update { it.copy(message = null) }

    private fun start(pullToRefresh: Boolean) {
        val id = appointmentId ?: return
        if (loadJob?.isActive == true) return
        state.update { it.copy(loading = it.appointment == null, loadError = null, refreshing = pullToRefresh) }
        loadJob = viewModelScope.launch {
            try {
                screenRequest({
                    val appointment = appointments.getAppointment(id)
                    state.update { it.copy(appointment = appointment) }
                }) { failure ->
                    state.update {
                        when {
                            it.appointment == null -> it.copy(loadError = appointmentErrorText(failure))
                            // 직접 당겼을 때만 알려요. 화면에 다시 들어올 때 실패하면 보던 현황을 그대로 둬요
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
