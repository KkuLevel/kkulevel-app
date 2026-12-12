package com.kkulevel.kkulevel.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kkulevel.kkulevel.data.model.LoginType
import com.kkulevel.kkulevel.feature.settings.data.NotificationKey
import com.kkulevel.kkulevel.feature.settings.data.NotificationSettingsPatch
import com.kkulevel.kkulevel.feature.settings.data.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel
    @Inject
    constructor(
        private val repository: SettingsRepository,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(SettingsUiState())
        val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

        init {
            load()
        }

        fun load() {
            _uiState.update { it.copy(isLoading = true, loadFailed = false) }
            viewModelScope.launch {
                try {
                    val settings = repository.getNotificationSettings()
                    // 로그인 방식만 못 읽으면 토글은 보여 주고 계정 구역만 숨겨요
                    val loginType =
                        try {
                            repository.getMe().loginType
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            null
                        }
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            notifications = settings,
                            showAccountSection = loginType == LoginType.EMAIL,
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _uiState.update { it.copy(isLoading = false, loadFailed = true) }
                }
            }
        }

        /** 먼저 뒤집어 보여 주고 요청해요. 실패하면 그 키만 되돌려요 */
        fun onToggle(
            key: NotificationKey,
            enabled: Boolean,
        ) {
            val current = _uiState.value
            if (key in current.pendingKeys || current.notifications[key] == enabled) return
            val previous = current.notifications[key]
            _uiState.update {
                it.copy(
                    notifications = it.notifications.with(key, enabled),
                    pendingKeys = it.pendingKeys + key,
                )
            }
            viewModelScope.launch {
                try {
                    val saved = repository.updateNotificationSettings(NotificationSettingsPatch.of(key, enabled))
                    _uiState.update {
                        it.copy(
                            notifications = it.notifications.with(key, saved[key]),
                            pendingKeys = it.pendingKeys - key,
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _uiState.update {
                        it.copy(
                            notifications = it.notifications.with(key, previous),
                            pendingKeys = it.pendingKeys - key,
                            message = SettingsMessage.TOGGLE_FAILED,
                        )
                    }
                }
            }
        }

        fun onMessageShown() {
            _uiState.update { it.copy(message = null) }
        }
    }
