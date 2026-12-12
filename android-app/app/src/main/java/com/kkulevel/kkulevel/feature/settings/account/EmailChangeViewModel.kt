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

/** 12-A 이메일 변경 */
@HiltViewModel
class EmailChangeViewModel
    @Inject
    constructor(
        private val repository: SettingsRepository,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(EmailChangeUiState())
        val uiState: StateFlow<EmailChangeUiState> = _uiState.asStateFlow()

        init {
            load()
        }

        fun load() {
            _uiState.update { it.copy(isLoading = true, loadFailed = false) }
            viewModelScope.launch {
                try {
                    val me = repository.getMe()
                    _uiState.update { it.copy(isLoading = false, currentEmail = me.email.orEmpty()) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _uiState.update { it.copy(isLoading = false, loadFailed = true) }
                }
            }
        }

        fun onNewEmailChange(value: String) {
            _uiState.update { it.copy(newEmail = value.take(AccountInputRules.EMAIL_MAX), emailTaken = false) }
        }

        fun onPasswordChange(value: String) {
            _uiState.update { it.copy(password = value.take(AccountInputRules.PASSWORD_MAX), wrongPassword = false) }
        }

        fun onSave() {
            val current = _uiState.value
            if (!current.canSave) return
            _uiState.update { it.copy(saving = true, message = null) }
            viewModelScope.launch {
                try {
                    val me = repository.changeEmail(current.newEmail.trim(), current.password)
                    _uiState.update { it.copy(saving = false, saved = true, currentEmail = me.email.orEmpty()) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: KkuApiException) {
                    _uiState.update {
                        when (e.code) {
                            AccountErrorCode.WRONG_PASSWORD -> it.copy(saving = false, wrongPassword = true)
                            AccountErrorCode.EMAIL_TAKEN -> it.copy(saving = false, emailTaken = true)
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
