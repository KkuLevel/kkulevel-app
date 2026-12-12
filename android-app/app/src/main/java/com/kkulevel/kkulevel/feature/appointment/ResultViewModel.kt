package com.kkulevel.kkulevel.feature.appointment

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kkulevel.kkulevel.data.model.AppointmentDetail
import com.kkulevel.kkulevel.data.model.AppointmentResult
import com.kkulevel.kkulevel.data.model.AppointmentStatus
import com.kkulevel.kkulevel.data.repository.AppointmentRepository
import com.kkulevel.kkulevel.data.repository.OnboardingRepository
import com.kkulevel.kkulevel.data.repository.PhotoRepository
import com.kkulevel.kkulevel.feature.screenRequest
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ResultUiState(
    val appointment: AppointmentDetail? = null,
    val result: AppointmentResult? = null,
    val loading: Boolean = true,
    /** 약속이나 결과를 불러오지 못했을 때의 문구 */
    val loadError: String? = null,
    /** 레벨 → 그 레벨의 내 첫 사진. 키가 없으면 아직 확인 전이고, 값이 null이면 사진이 없어요. */
    val photoPaths: Map<Int, String?> = emptyMap(),
    /** 결과 레벨의 내 사진을 받지 못했어요. 사진이 있는지 몰라서 기준 착장만 보여 주고 [내 사진 등록하기]는 숨겨요. */
    val photoFailed: Boolean = false,
    /** 레벨 → 내가 그 점수를 준 기준 착장. null이면 아직 받는 중이에요. */
    val outfitPaths: Map<Int, String>? = null,
) {
    /** 결과가 나온 약속이에요. 홈 카드처럼 끝난 약속도 결과가 있어요. */
    val hasResult: Boolean
        get() = appointment?.status == AppointmentStatus.RESULTED || appointment?.status == AppointmentStatus.DONE

    /** 내 스케일로 바꾼 결과 레벨 (C-5). 레벨을 내지 않았으면 null이에요. */
    val level: Int?
        get() = result?.resultLevel

    val photoPath: String?
        get() = level?.let { photoPaths[it] }

    /** 그 레벨에 내 사진이 없다고 확인됐어요. 받지 못했을 때는 확인 전이라 false예요. */
    private val photoMissing: Boolean
        get() = level?.let { photoPaths.containsKey(it) && photoPaths[it] == null } == true

    /** 내 사진이 없거나 받지 못했을 때만 기준 착장을 보여 줘요. 사진이 있는데 착장이 먼저 번쩍이지 않게요. */
    val outfitPath: String?
        get() = level?.takeIf { photoPath == null && (photoMissing || photoFailed) }?.let { outfitPaths?.get(it) }

    /** 그 레벨에 내 사진이 없다고 확인됐으면 [내 사진 등록하기]로 08-C를 열어요. */
    val canRegisterPhoto: Boolean
        get() = photoMissing

    /** 아직 결과가 없는 약속에서 05·05-B 중 어디로 보낼지 */
    val mySubmitted: Boolean
        get() = appointment?.participants?.any { it.isMe && it.submitted } == true
}

/** 06 결과 */
@HiltViewModel
class ResultViewModel @Inject constructor(
    private val appointments: AppointmentRepository,
    private val photos: PhotoRepository,
    private val onboarding: OnboardingRepository,
) : ViewModel() {
    private val state = MutableStateFlow(ResultUiState())
    val uiState: StateFlow<ResultUiState> = state.asStateFlow()

    private var appointmentId: Long? = null
    private var loadJob: Job? = null
    private var photoJob: Job? = null
    private var outfitsRequested = false

    init {
        // 08-C·08-D에서 사진을 올리면 저장소가 그 레벨을 다시 불러와 여기에도 바로 반영돼요
        viewModelScope.launch {
            photos.photosByLevel.collect { byLevel ->
                state.update { it.copy(photoPaths = byLevel.mapValues { (_, list) -> list.firstOrNull()?.imageUrl }) }
            }
        }
    }

    /**
     * 화면이 보일 때마다 불러요. 결과는 나온 뒤에 바뀌지 않아서(A-7) 한 번 받으면 다시 부르지 않아요.
     * 사진만 받지 못했으면 다시 보일 때 사진을 다시 받아요.
     * 들어올 때는 약속부터 다시 받아요. 홈·05-B·푸시 어디서 들어와도 결과가 나왔는지 맞추려고요.
     */
    fun load(id: Long) {
        appointmentId = id
        val current = state.value
        if (current.result != null) {
            if (current.photoFailed) current.level?.let(::loadPhoto)
            return
        }
        if (loadJob?.isActive == true) return
        state.update { it.copy(loading = true, loadError = null) }
        loadJob = viewModelScope.launch {
            try {
                screenRequest({
                    val appointment = appointments.getAppointment(id)
                    state.update { it.copy(appointment = appointment) }
                    if (state.value.hasResult) {
                        val result = appointments.getResult(id)
                        state.update { it.copy(result = result) }
                        result.resultLevel?.let(::loadPhoto)
                    }
                }) { failure ->
                    state.update { if (it.result == null) it.copy(loadError = appointmentErrorText(failure)) else it }
                }
            } finally {
                state.update { it.copy(loading = false) }
            }
        }
    }

    fun retry() {
        appointmentId?.let(::load)
    }

    /** 08-D에서 저장하고 돌아왔어요 (#189). 저장한 레벨의 사진만 다시 불러요. */
    fun onPhotoSaved(level: Int) {
        if (level !in 1..5) return
        state.update { if (level == it.level) it.copy(photoFailed = false) else it }
        viewModelScope.launch {
            // 저장할 때 저장소가 이미 반영했으니, 여기서 실패해도 보던 사진은 그대로 둬요
            screenRequest({ photos.refresh(level) }) {}
        }
    }

    /** `GET /photos?level=`과 기준 착장. 08에서 이미 불러온 레벨은 저장소 상태를 그대로 써요. */
    private fun loadPhoto(level: Int) {
        if (!outfitsRequested) {
            outfitsRequested = true
            viewModelScope.launch {
                screenRequest({
                    val outfits = onboarding.getLevelOutfits().associate { it.level to it.imageUrl }
                    state.update { it.copy(outfitPaths = outfits) }
                }) {
                    state.update { it.copy(outfitPaths = emptyMap()) }
                }
            }
        }
        if (level in state.value.photoPaths || photoJob?.isActive == true) return
        photoJob = viewModelScope.launch {
            screenRequest({
                photos.refresh(level)
                state.update { if (level == it.level) it.copy(photoFailed = false) else it }
            }) {
                state.update { if (level in it.photoPaths) it else it.copy(photoFailed = true) }
            }
        }
    }
}
