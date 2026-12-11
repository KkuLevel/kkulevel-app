package com.kkulevel.kkulevel.feature.appointment

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kkulevel.kkulevel.data.model.CreateAppointmentRequest
import com.kkulevel.kkulevel.data.repository.AppointmentRepository
import com.kkulevel.kkulevel.feature.errorCode
import com.kkulevel.kkulevel.feature.screenRequest
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AppointmentCreateUiState(
    val form: AppointmentFormValue = AppointmentFormValue(),
    /** 만드는 중이거나, 만들고 다음 화면으로 넘어가는 중 */
    val saving: Boolean = false,
    /** 409 SCALE_REQUIRED. 기준 착장 평가 안내창을 띄워요. */
    val needsScale: Boolean = false,
    /** 스낵바로 한 번 보여 줄 오류 문구 */
    val message: String? = null,
    /** 만든 약속. 이 값이 생기면 화면이 다음 화면으로 넘어가요. */
    val createdId: Long? = null,
) {
    val canSubmit: Boolean
        get() = form.ready && !saving
}

/** 04 약속 만들기 */
@HiltViewModel
class AppointmentCreateViewModel internal constructor(
    private val appointments: AppointmentRepository,
    private val clock: Clock,
) : ViewModel() {
    @Inject constructor(appointments: AppointmentRepository) : this(appointments, Clock.systemDefaultZone())

    private val state = MutableStateFlow(AppointmentCreateUiState())
    val uiState: StateFlow<AppointmentCreateUiState> = state.asStateFlow()

    /** 날짜 선택창이 이날부터 보여 줘요. */
    val today: LocalDate
        get() = LocalDate.now(clock)

    fun onFormChange(form: AppointmentFormValue) {
        state.update { if (it.saving) it else it.copy(form = form) }
    }

    fun submit() {
        val current = state.value
        val startsAt = current.form.startsAt(clock.zone)
        if (!current.canSubmit || startsAt == null) return
        state.update { it.copy(saving = true, message = null) }
        viewModelScope.launch {
            try {
                screenRequest(
                    {
                        val created = appointments.createAppointment(
                            CreateAppointmentRequest(current.form.trimmedTitle, startsAt, current.form.placeOrNull),
                        )
                        // 다음 화면으로 넘어갈 때까지 버튼을 꺼 둬서 같은 약속을 두 번 만들지 않게 해요
                        state.update { it.copy(createdId = created.id) }
                    },
                ) { failure ->
                    state.update {
                        if (errorCode(failure) == "SCALE_REQUIRED") {
                            it.copy(needsScale = true)
                        } else {
                            it.copy(message = appointmentErrorText(failure))
                        }
                    }
                }
            } finally {
                state.update { if (it.createdId == null) it.copy(saving = false) else it }
            }
        }
    }

    fun onMessageShown() = state.update { it.copy(message = null) }

    fun onScaleDialogClosed() = state.update { it.copy(needsScale = false) }
}
