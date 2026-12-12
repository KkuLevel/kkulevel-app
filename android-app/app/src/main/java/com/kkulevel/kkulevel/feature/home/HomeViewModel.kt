package com.kkulevel.kkulevel.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kkulevel.kkulevel.core.designsystem.KKU_NETWORK_ERROR
import com.kkulevel.kkulevel.data.repository.AppointmentRepository
import com.kkulevel.kkulevel.data.repository.FeedbackRepository
import com.kkulevel.kkulevel.feature.errorCode
import com.kkulevel.kkulevel.feature.screenRequest
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.ZonedDateTime
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * 03 홈. `GET /appointments`로 카드 목록을, `GET /feedback/pending`으로 배너를 불러요.
 *
 * 배너는 피드백 저장소의 [FeedbackRepository.pending]을 그대로 따라가요. 07-B에서 제출하면 저장소가 목록을
 * 다시 불러오니 홈으로 돌아왔을 때 배너가 다음 약속으로 바뀌거나 사라져요.
 * 약속 목록은 이 ViewModel만 들고 있어요. 로그아웃하면 탭 기록과 함께 지워져요.
 */
@HiltViewModel
class HomeViewModel internal constructor(
    private val appointments: AppointmentRepository,
    private val feedback: FeedbackRepository,
    private val clock: Clock,
) : ViewModel() {
    @Inject
    constructor(appointments: AppointmentRepository, feedback: FeedbackRepository) :
        this(appointments, feedback, Clock.systemDefaultZone())

    private val list = MutableStateFlow<HomeAppointments>(HomeAppointments.Loading)
    private val refreshing = MutableStateFlow(false)

    /** 마지막 조회에서 대기 목록을 불러왔는지. 못 불러왔으면 배너를 숨겨요. 배너 때문에 홈 목록이 막히지 않게 해요. */
    private val pendingLoaded = MutableStateFlow(false)
    private var loading: Job? = null

    val uiState: StateFlow<HomeUiState> =
        combine(list, feedback.pending, pendingLoaded, refreshing) { list, pending, loaded, refreshing ->
            val banner = if (loaded) pending?.let { feedbackBanner(it, ZonedDateTime.now(clock)) } else null
            HomeUiState(list, banner, refreshing)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, HomeUiState())

    /** 홈이 보일 때마다 불러요. 이미 목록이 있으면 그대로 보여 주면서 바꿔요. */
    fun load() = start(pullToRefresh = false)

    /** 당겨서 새로고침. 배너도 같이 다시 불러요. */
    fun refresh() = start(pullToRefresh = true)

    private fun start(pullToRefresh: Boolean) {
        if (loading?.isActive == true) return
        if (list.value !is HomeAppointments.Loaded) list.value = HomeAppointments.Loading
        refreshing.value = pullToRefresh
        loading = viewModelScope.launch {
            try {
                coroutineScope {
                    launch { loadBanner() }
                    loadAppointments()
                }
            } finally {
                refreshing.value = false
            }
        }
    }

    private suspend fun loadAppointments() {
        screenRequest(
            { list.value = homeSections(appointments.getAppointments(), ZonedDateTime.now(clock)) },
            { failure ->
                // 이미 보여 주던 목록은 남겨 둬요
                if (list.value !is HomeAppointments.Loaded) list.value = HomeAppointments.Error(listError(failure))
            },
        )
    }

    private suspend fun loadBanner() {
        screenRequest(
            {
                feedback.refreshPending()
                pendingLoaded.value = true
            },
            { pendingLoaded.value = false },
        )
    }

    private fun listError(failure: Exception): String = when (errorCode(failure)) {
        "NETWORK_ERROR", "TIMEOUT" -> KKU_NETWORK_ERROR
        else -> "약속을 불러오지 못했어요"
    }
}
