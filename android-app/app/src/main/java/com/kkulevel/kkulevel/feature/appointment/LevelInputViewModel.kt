package com.kkulevel.kkulevel.feature.appointment

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kkulevel.kkulevel.data.model.AppointmentDetail
import com.kkulevel.kkulevel.data.model.AppointmentStatus
import com.kkulevel.kkulevel.data.repository.AppointmentRepository
import com.kkulevel.kkulevel.data.repository.OnboardingRepository
import com.kkulevel.kkulevel.data.repository.PhotoRepository
import com.kkulevel.kkulevel.feature.errorCode
import com.kkulevel.kkulevel.feature.screenRequest
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LevelInputUiState(
    val appointment: AppointmentDetail? = null,
    val loading: Boolean = true,
    /** 약속을 처음 불러오지 못했을 때의 문구. 한 번 불러온 뒤에는 다시 불러오다 실패해도 화면을 그대로 둬요. */
    val loadError: String? = null,
    /** 사용자가 고른 값. 고르기 전에는 서버의 내 레벨(수정할 때)을 보여 줘요. */
    val picked: Int? = null,
    /** 레벨 → 그 레벨의 내 첫 사진. 키가 없으면 아직 확인 전이고, 값이 null이면 사진이 없어요. */
    val photoPaths: Map<Int, String?> = emptyMap(),
    /** 레벨 → 내가 그 점수를 준 기준 착장. null이면 아직 받는 중이에요. */
    val outfitPaths: Map<Int, String>? = null,
    val submitting: Boolean = false,
    /** 스낵바로 한 번 보여 줄 오류 문구 */
    val message: String? = null,
    /** 제출했어요. 05-B로 가요. */
    val submitted: Boolean = false,
) {
    /**
     * 화면에 보여 줄 레벨. 입력을 받지 않는 약속이면 서버의 내 레벨만 써요.
     * 고르던 값이 제출되지 못한 채 결과가 나오거나 취소돼도, 낸 값처럼 남지 않게요.
     */
    val level: Int?
        get() = if (notice != null) appointment?.myLevel else picked ?: appointment?.myLevel

    /** 이미 낸 약속이면 버튼이 [이 레벨로 수정]이에요. */
    val mySubmitted: Boolean
        get() = appointment?.participants?.any { it.isMe && it.submitted } == true

    /** 입력을 받지 않는 약속의 안내. 있으면 슬라이더와 제출을 막아요. */
    val notice: String?
        get() = appointment?.let { closedNotice(it.status) }

    val editable: Boolean
        get() = appointment != null && notice == null && !submitting && !submitted

    val canSubmit: Boolean
        get() = editable && level != null

    val photoPath: String?
        get() = level?.let { photoPaths[it] }

    /** 내 사진이 없다고 확인된 레벨만 기준 착장을 보여 줘요. 사진이 있는데 착장이 먼저 번쩍이지 않게요. */
    val outfitPath: String?
        get() = level?.takeIf { photoPaths.containsKey(it) && photoPaths[it] == null }?.let { outfitPaths?.get(it) }
}

/** 05 레벨 입력 */
@HiltViewModel
class LevelInputViewModel @Inject constructor(
    private val appointments: AppointmentRepository,
    private val photos: PhotoRepository,
    private val onboarding: OnboardingRepository,
) : ViewModel() {
    private val state = MutableStateFlow(LevelInputUiState())
    val uiState: StateFlow<LevelInputUiState> = state.asStateFlow()

    private var appointmentId: Long? = null
    private var loadJob: Job? = null

    /** 사진을 받지 못한 레벨. 사진 대신 보여 주는 것이라 다시 시도하지 않고 사진이 없는 것으로 봐요. */
    private val failedPhotoLevels = MutableStateFlow(emptySet<Int>())
    private val requestedPhotoLevels = mutableSetOf<Int>()

    init {
        // 08에서 사진을 올리거나 지우면 저장소가 바뀐 레벨을 다시 불러와 여기에도 바로 반영돼요
        viewModelScope.launch {
            combine(photos.photosByLevel, failedPhotoLevels) { byLevel, failed ->
                failed.associateWith { null as String? } + byLevel.mapValues { (_, list) -> list.firstOrNull()?.imageUrl }
            }.collect { paths -> state.update { it.copy(photoPaths = paths) } }
        }
    }

    /** 화면이 보일 때마다 불러요. 처음에는 기준 착장도 받아 두고, 다음부터는 약속만 다시 불러 상태를 맞춰요. */
    fun load(id: Long) {
        if (appointmentId == null) {
            appointmentId = id
            loadOutfits()
        }
        if (loadJob?.isActive == true) return
        state.update { it.copy(loading = it.appointment == null, loadError = null) }
        loadJob = viewModelScope.launch {
            screenRequest({
                val appointment = appointments.getAppointment(id)
                state.update { it.copy(appointment = appointment, loading = false) }
                state.value.level?.let(::requestPhoto)
            }) { failure ->
                state.update {
                    if (it.appointment == null) it.copy(loading = false, loadError = appointmentErrorText(failure))
                    else it.copy(loading = false)
                }
            }
        }
    }

    fun retry() {
        appointmentId?.let(::load)
    }

    fun onLevelChange(level: Int) {
        if (!state.value.editable || level !in 1..5) return
        state.update { it.copy(picked = level) }
        requestPhoto(level)
    }

    /** `PUT /appointments/{id}/my-level`. 결과가 나오기 전에는 몇 번이든 고칠 수 있어요 (A-7). */
    fun submit() {
        val current = state.value
        val appointment = current.appointment ?: return
        val level = current.level ?: return
        if (!current.canSubmit) return
        state.update { it.copy(submitting = true, message = null) }
        viewModelScope.launch {
            try {
                screenRequest({
                    val updated = appointments.submitMyLevel(appointment.id, level)
                    state.update { it.copy(appointment = updated, submitted = true) }
                }) { failure ->
                    state.update { it.copy(message = appointmentErrorText(failure)) }
                    // 그사이 결과가 나왔거나 취소됐으면 새 상태를 보여 줘요
                    if (errorCode(failure) in RELOAD_CODES) reload(appointment.id)
                }
            } finally {
                // 제출했으면 05-B로 넘어갈 때까지 버튼을 계속 막아요
                state.update { if (it.submitted) it else it.copy(submitting = false) }
            }
        }
    }

    fun onMessageShown() = state.update { it.copy(message = null) }

    private suspend fun reload(id: Long) {
        screenRequest({
            val appointment = appointments.getAppointment(id)
            state.update { it.copy(appointment = appointment) }
        }) {}
    }

    private fun loadOutfits() {
        viewModelScope.launch {
            screenRequest({
                val outfits = onboarding.getLevelOutfits().associate { it.level to it.imageUrl }
                state.update { it.copy(outfitPaths = outfits) }
            }) {
                state.update { it.copy(outfitPaths = emptyMap()) }
            }
        }
    }

    /** `GET /photos?level=`. 한 번 확인한 레벨은 저장소 상태를 그대로 써요. */
    private fun requestPhoto(level: Int) {
        if (level in state.value.photoPaths || !requestedPhotoLevels.add(level)) return
        viewModelScope.launch {
            screenRequest({ photos.refresh(level) }) {
                failedPhotoLevels.update { it + level }
            }
        }
    }

    private companion object {
        val RELOAD_CODES = setOf("APPOINTMENT_NOT_COLLECTING", "APPOINTMENT_ALREADY_CANCELLED")
    }
}

/** 결과가 나온 약속이면 [결과 보기]를 보여 줘요. */
internal val LevelInputUiState.canOpenResult: Boolean
    get() = appointment?.status == AppointmentStatus.RESULTED
