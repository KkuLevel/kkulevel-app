package com.kkulevel.kkulevel.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kkulevel.kkulevel.feature.auth.ApiFailure
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RateUiState(
    val loading: Boolean = true,
    val loadFailed: Boolean = false,
    val outfits: List<Outfit> = emptyList(),
    val levelLabels: Map<Int, String> = DEFAULT_LEVEL_LABELS,
    val index: Int = 0,
    /** 착장 id → 고른 점수. 뒤로 가도 남아요. */
    val scores: Map<Long, Int> = emptyMap(),
    val submitting: Boolean = false,
    val message: String? = null,
    val submitted: Boolean = false,
) {
    val outfit: Outfit? get() = outfits.getOrNull(index)
    val score: Int? get() = outfit?.let { scores[it.id] }
    val isLast: Boolean get() = index == outfits.lastIndex
    val canProceed: Boolean get() = score != null && !submitting
}

class RateViewModel(private val store: OnboardingStore) : ViewModel() {
    private val _state = MutableStateFlow(RateUiState())
    val state: StateFlow<RateUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun retry() = load()

    fun select(score: Int) {
        if (score !in 1..5) return
        _state.update {
            val outfit = it.outfit
            if (outfit == null || it.submitting) it else it.copy(scores = it.scores + (outfit.id to score))
        }
    }

    /** 다음 착장으로 가요. 마지막이면 한 번에 제출해요. */
    fun next() {
        val current = _state.value
        if (!current.canProceed) return
        if (!current.isLast) {
            _state.update { it.copy(index = it.index + 1) }
            return
        }
        submit(current)
    }

    /** 이전 착장으로 갔으면 `true`. 첫 착장이면 `false`라서 화면을 닫아요. 제출 중에는 아무것도 안 해요. */
    fun back(): Boolean {
        val current = _state.value
        if (current.submitting) return true
        if (current.index == 0) return false
        _state.update { it.copy(index = it.index - 1) }
        return true
    }

    fun onMessageShown() = _state.update { it.copy(message = null) }

    fun onNavigated() = _state.update { it.copy(submitted = false) }

    private fun load() {
        _state.value = RateUiState()
        viewModelScope.launch {
            try {
                val set = store.outfits()
                _state.value = RateUiState(loading = false, outfits = set.outfits, levelLabels = set.levelLabels)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.value = RateUiState(loading = false, loadFailed = true)
            }
        }
    }

    private fun submit(current: RateUiState) {
        _state.update { it.copy(submitting = true, message = null) }
        viewModelScope.launch {
            try {
                store.submit(current.outfits.associate { it.id to current.scores.getValue(it.id) })
                _state.update { it.copy(submitted = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiFailure) {
                val text = when (e.code) {
                    "SCALE_NOT_FITTABLE" -> "이 점수로는 내 기준을 만들 수 없어요. 착장마다 조금 더 다양하게 골라 주세요"
                    ApiFailure.NETWORK, ApiFailure.TIMEOUT -> "인터넷 연결을 확인해 주세요"
                    else -> FAILED
                }
                _state.update { it.copy(message = text) }
            } catch (_: Exception) {
                _state.update { it.copy(message = FAILED) }
            } finally {
                _state.update { it.copy(submitting = false) }
            }
        }
    }

    private companion object {
        const val FAILED = "저장하지 못했어요. 잠시 후 다시 시도해 주세요"
    }
}
