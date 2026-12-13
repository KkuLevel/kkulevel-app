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

    /**
     * 마지막 조회에서 대기 목록을 불러온 시각. null이면 못 불러온 것이라 배너를 숨겨요. 배너 때문에 홈 목록이 막히지 않게 해요.
     * 배너의 "오늘"·"어제"는 이 시각으로 정해서, 날짜가 바뀐 뒤 다시 불러오면 문구도 바뀌어요.
     */
    private val pendingLoadedAt = MutableStateFlow<ZonedDateTime?>(null)
    private var loading: Job? = null

    /** 불러오는 동안 다시 불렸어요. 끝나면 한 번 더 불러 마지막 상태를 맞춰요. */
    private var loadAgain = false

    val uiState: StateFlow<HomeUiState> =
        combine(list, feedback.pending, pendingLoadedAt, refreshing) { list, pending, loadedAt, refreshing ->
            val banner = loadedAt?.let { now -> pending?.let { feedbackBanner(it, now) } }
            val levels = if (loadedAt == null) emptyMap() else pending.orEmpty().associate { it.appointmentId to it.myLevel }
            HomeUiState(list, banner, refreshing, levels)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, HomeUiState())

    /** 홈이 보일 때마다 불러요. 이미 목록이 있으면 그대로 보여 주면서 바꿔요. */
    fun load() = start(pullToRefresh = false)

    /** 당겨서 새로고침. 배너도 같이 다시 불러요. */
    fun refresh() = start(pullToRefresh = true)

    private fun start(pullToRefresh: Boolean) {
        if (pullToRefresh) refreshing.value = true
        // 불러오는 중이면 버리지 않고, 끝난 뒤 한 번 더 불러요. 05에서 제출하고 돌아온 사이에 시작한 조회가
        // 제출 전 목록을 받아 와도 카드가 "내 입력 필요"로 남지 않게요. 서버는 한 번에 하나씩만 불러요.
        if (loading?.isActive == true) {
            loadAgain = true
            return
        }
        if (list.value !is HomeAppointments.Loaded) list.value = HomeAppointments.Loading
        loading = viewModelScope.launch {
            try {
                do {
                    loadAgain = false
                    coroutineScope {
                        launch { loadBanner() }
                        loadAppointments()
                    }
                } while (loadAgain)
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
                pendingLoadedAt.value = ZonedDateTime.now(clock)
            },
            { pendingLoadedAt.value = null },
        )
    }

    private fun listError(failure: Exception): String = when (errorCode(failure)) {
        "NETWORK_ERROR", "TIMEOUT" -> KKU_NETWORK_ERROR
        else -> "약속을 불러오지 못했어요"
    }
}
