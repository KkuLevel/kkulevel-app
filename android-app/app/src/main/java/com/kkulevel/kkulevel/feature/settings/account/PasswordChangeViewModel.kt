package com.kkulevel.kkulevel.feature.settings.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kkulevel.kkulevel.core.network.KkuApiException
import com.kkulevel.kkulevel.data.model.AccountInputRules
import com.kkulevel.kkulevel.feature.settings.data.AccountErrorCode
import com.kkulevel.kkulevel.feature.settings.data.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 12-B 비밀번호 변경. 성공해도 이 기기 세션은 그대로라 토큰을 건드리지 않아요 */
@HiltViewModel
class PasswordChangeViewModel
    @Inject
    constructor(
        private val repository: SettingsRepository,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(PasswordChangeUiState())
        val uiState: StateFlow<PasswordChangeUiState> = _uiState.asStateFlow()

        fun onCurrentPasswordChange(value: String) {
            _uiState.update { it.copy(currentPassword = value.take(AccountInputRules.PASSWORD_MAX), wrongPassword = false) }
        }

        /** 가입 화면처럼 자르지 않고 규칙 검사가 막아요. 잘라 버리면 사용자가 모르는 비밀번호가 저장돼요 */
        fun onNewPasswordChange(value: String) {
            _uiState.update { it.copy(newPassword = value) }
        }

        fun onConfirmPasswordChange(value: String) {
            _uiState.update { it.copy(confirmPassword = value) }
        }

        fun onSave() {
            val current = _uiState.value
            if (!current.canSave) return
            _uiState.update { it.copy(saving = true, message = null) }
            viewModelScope.launch {
                try {
                    repository.changePassword(current.currentPassword, current.newPassword)
                    _uiState.update { it.copy(saving = false, saved = true) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: KkuApiException) {
                    _uiState.update {
                        when (e.code) {
                            AccountErrorCode.WRONG_PASSWORD -> it.copy(saving = false, wrongPassword = true)
                            else -> it.copy(saving = false, message = accountMessageFor(e.code))
                        }
                    }
                } catch (e: Exception) {
                    _uiState.update { it.copy(saving = false, message = AccountMessage.FAILED) }
                }
            }
        }

        fun onMessageShown() {
            _uiState.update { it.copy(message = null) }
        }

        fun onSavedHandled() {
            _uiState.update { it.copy(saved = false) }
        }
    }
