package com.kkulevel.kkulevel.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface IntroUiState {
    data object Loading : IntroUiState

    data class Ready(val outfitCount: Int, val previews: List<String>) : IntroUiState

    data object Failed : IntroUiState
}

class IntroViewModel(private val store: OnboardingStore) : ViewModel() {
    private val _state = MutableStateFlow<IntroUiState>(IntroUiState.Loading)
    val state: StateFlow<IntroUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun retry() = load()

    private fun load() {
        _state.value = IntroUiState.Loading
        viewModelScope.launch {
            _state.value = try {
                val outfits = store.outfits().outfits
                IntroUiState.Ready(outfits.size, outfits.take(3).map { it.imageUrl })
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                IntroUiState.Failed
            }
        }
    }
}
