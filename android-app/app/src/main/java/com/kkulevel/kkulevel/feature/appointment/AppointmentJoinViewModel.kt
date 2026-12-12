package com.kkulevel.kkulevel.feature.appointment

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kkulevel.kkulevel.core.network.KkuApiException
import com.kkulevel.kkulevel.data.fake.FakeApiException
import com.kkulevel.kkulevel.data.model.AppointmentStatus
import com.kkulevel.kkulevel.data.model.InvitePreview
import com.kkulevel.kkulevel.data.model.ParticipantStatus
import com.kkulevel.kkulevel.data.repository.AppointmentRepository
import com.kkulevel.kkulevel.feature.errorCode
import com.kkulevel.kkulevel.feature.screenRequest
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 서버 초대 코드 칸 길이예요 (`INVITE_CODE_MAX_LENGTH`). 지금 코드는 6자리예요. */
internal const val INVITE_CODE_MAX = 16

/** 초대 코드는 영문 대문자와 숫자로만 보여 줘요. 공백은 빼요. 서버는 대소문자를 구분하지 않아요. */
internal fun normalizeInviteCode(value: String): String =
    value.filter { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' }.uppercase().take(INVITE_CODE_MAX)

/** 이 미리보기에서 [참여]를 누를 수 있는지. 이미 참여했거나 입력을 받지 않는 약속이면 못 눌러요. */
internal val InvitePreview.canJoin: Boolean
    get() = status == AppointmentStatus.COLLECTING && myStatus != ParticipantStatus.JOINED

enum class JoinWork { LookUp, Join, Decline }

sealed interface JoinDestination {
    /** 참여했어요. 04-C나 05로 가요. */
    data class Joined(val appointmentId: Long) : JoinDestination

    /** 거절했어요. 홈으로 가요. */
    data object Declined : JoinDestination
}

data class AppointmentJoinUiState(
    /** 입력한 코드. 미리보기를 띄운 뒤에는 그 약속의 코드예요. */
    val code: String = "",
    /** 코드 칸 아래에 보여 줄 오류 */
    val codeError: String? = null,
    /** null이면 코드 입력 단계, 있으면 미리보기 단계예요. */
    val preview: InvitePreview? = null,
    val work: JoinWork? = null,
    /** 참여가 409 SCALE_REQUIRED. 기준 착장 평가 안내창을 띄워요. */
    val needsScale: Boolean = false,
    /** 스낵바로 한 번 보여 줄 오류 문구 */
    val message: String? = null,
    val destination: JoinDestination? = null,
) {
    /** 요청 중이거나 다음 화면으로 넘어가는 중 */
    val busy: Boolean
        get() = work != null || destination != null

    val canLookUp: Boolean
        get() = code.isNotEmpty() && !busy
}

/** 04-B 초대 코드로 약속 참여 */
@HiltViewModel
class AppointmentJoinViewModel @Inject constructor(
    private val appointments: AppointmentRepository,
    private val inviteCodes: InviteCodeKeeper,
) : ViewModel() {
    private val state = MutableStateFlow(AppointmentJoinUiState())
    val uiState: StateFlow<AppointmentJoinUiState> = state.asStateFlow()
    private var started = false

    /** 경로로 코드가 왔으면(로그인·02-9에서 돌아옴) 바로 미리보기를 불러요. 화면이 다시 그려져도 한 번만 해요. */
    fun start(initialCode: String?) {
        if (started) return
        started = true
        val code = normalizeInviteCode(initialCode.orEmpty())
        if (code.isEmpty()) return
        state.update { it.copy(code = code) }
        lookUp()
    }

    fun onCodeChange(value: String) = state.update {
        if (it.busy || it.preview != null) it else it.copy(code = normalizeInviteCode(value), codeError = null)
    }

    /** `GET /appointments/invites/{code}` */
    fun lookUp() {
        val current = state.value
        if (!current.canLookUp || current.preview != null) return
        state.update { it.copy(work = JoinWork.LookUp, codeError = null) }
        viewModelScope.launch {
            try {
                screenRequest({
                    val preview = appointments.getInvite(current.code)
                    state.update { it.copy(preview = preview) }
                }) { failure ->
                    // 401이면 네트워크가 세션을 끝내고 앱이 01-A로 가요. 로그인하면 이 코드로 04-B가 다시 열려요.
                    if (isUnauthorized(failure)) inviteCodes.keepAfterSignOut(current.code)
                    state.update { it.copy(codeError = appointmentErrorText(failure)) }
                }
            } finally {
                state.update { it.copy(work = null) }
            }
        }
    }

    /** `POST /appointments/join` */
    fun join() {
        val current = state.value
        val preview = current.preview ?: return
        if (current.busy || !preview.canJoin) return
        state.update { it.copy(work = JoinWork.Join, message = null) }
        viewModelScope.launch {
            try {
                screenRequest({
                    val joined = appointments.joinAppointment(current.code)
                    state.update { it.copy(destination = JoinDestination.Joined(joined.id)) }
                }) { failure ->
                    if (isUnauthorized(failure)) {
                        inviteCodes.keepAfterSignOut(current.code)
                        return@screenRequest
                    }
                    when (errorCode(failure)) {
                        "SCALE_REQUIRED" -> state.update { it.copy(needsScale = true) }
                        // 그새 결과가 나오거나 취소됐으면 미리보기를 다시 불러 안내를 바꿔요
                        "APPOINTMENT_NOT_COLLECTING", "APPOINTMENT_ALREADY_CANCELLED" -> {
                            state.update { it.copy(message = appointmentErrorText(failure)) }
                            reloadPreview(current.code)
                        }
                        else -> state.update { it.copy(message = appointmentErrorText(failure)) }
                    }
                }
            } finally {
                state.update { it.copy(work = null) }
            }
        }
    }

    /** `POST /appointments/{id}/decline`. 서버가 만든 사람에게 알려요. */
    fun decline() {
        val current = state.value
        val preview = current.preview ?: return
        if (current.busy || !preview.canJoin || preview.myStatus == ParticipantStatus.DECLINED) return
        state.update { it.copy(work = JoinWork.Decline, message = null) }
        viewModelScope.launch {
            try {
                screenRequest({
                    appointments.declineAppointment(preview.id)
                    state.update { it.copy(destination = JoinDestination.Declined) }
                }) { failure ->
                    if (isUnauthorized(failure)) {
                        inviteCodes.keepAfterSignOut(current.code)
                    } else {
                        state.update { it.copy(message = appointmentErrorText(failure)) }
                        reloadPreview(current.code)
                    }
                }
            } finally {
                state.update { it.copy(work = null) }
            }
        }
    }

    /** [평가하러 가기]. 평가를 마친 02-9가 이 코드로 [초대받은 약속 보기]를 보여 줘요. */
    fun onAssess() {
        inviteCodes.keep(state.value.code)
        state.update { it.copy(needsScale = false) }
    }

    fun onScaleDialogClosed() = state.update { it.copy(needsScale = false) }

    fun onMessageShown() = state.update { it.copy(message = null) }

    private suspend fun reloadPreview(code: String) {
        screenRequest({
            val preview = appointments.getInvite(code)
            state.update { it.copy(preview = preview) }
        }) {}
    }
}

private fun isUnauthorized(failure: Exception): Boolean = when (failure) {
    is KkuApiException -> failure.status == 401
    is FakeApiException -> failure.statusCode == 401
    else -> false
}
