package com.kkulevel.kkulevel.feature.sample

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

/** 저장소가 필요하면 생성자에 받아요 (Hilt가 넣어 줘요) */
@HiltViewModel
class SampleViewModel
    @Inject
    constructor() : ViewModel() {
        private val _uiState = MutableStateFlow(SampleUiState())
        val uiState: StateFlow<SampleUiState> = _uiState.asStateFlow()

        fun onIncrement() {
            _uiState.update { it.copy(count = it.count + 1) }
        }
    }
