package com.kkulevel.kkulevel.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class NicknameUiState(
    val nickname: String = "",
    val agreed: Boolean = false,
    val ageConfirmed: Boolean = false,
    val saving: Boolean = false,
    val message: String? = null,
    val destination: AuthDestination? = null,
) {
    /** 비어 있으면 에러 대신 도움말을 그대로 둬요. */
    val nicknameError: String?
        get() = if (nickname.isBlank() || AuthRules.isNickname(nickname)) null else "2~10자로 입력해 주세요"

    val canSubmit: Boolean get() = !saving && agreed && ageConfirmed && AuthRules.isNickname(nickname)
}

class NicknameViewModel(
    private val session: AuthSession,
    private val invite: PendingInviteCode,
) : ViewModel() {
    private val _state = MutableStateFlow(NicknameUiState())
    val state: StateFlow<NicknameUiState> = _state.asStateFlow()

    fun onNicknameChange(value: String) =
        _state.update { it.copy(nickname = value) }

    fun onAgreedChange(value: Boolean) = _state.update { it.copy(agreed = value) }

    fun onAgeConfirmedChange(value: Boolean) = _state.update { it.copy(ageConfirmed = value) }

    /** 로그인은 이미 끝났어요. 뒤로 가면 닉네임·약관 없이 01-A에 남으니까 막아요. */
    fun onBackBlocked() = _state.update { it.copy(message = "닉네임을 정하고 약관에 동의하면 다음으로 넘어가요") }

    fun onMessageShown() = _state.update { it.copy(message = null) }

    fun onNavigated() = _state.update { it.copy(destination = null) }

    fun submit() {
        val current = _state.value
        if (!current.canSubmit) return
        _state.update { it.copy(saving = true, message = null) }
        viewModelScope.launch {
            try {
                val user = session.updateNickname(current.nickname.trim())
                // 방금 저장했으니 01-C로 다시 보내지 않아요
                val destination =
                    if (user.onboarded) homeOrInvite(invite) else AuthDestination.OnboardingIntro
                _state.update { it.copy(destination = destination) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiFailure) {
                val text = when (e.code) {
                    "INVALID_REQUEST" -> "사용할 수 없는 닉네임이에요. 다른 닉네임을 입력해 주세요"
                    ApiFailure.NETWORK, ApiFailure.TIMEOUT -> "인터넷 연결을 확인해 주세요"
                    else -> FAILED
                }
                _state.update { it.copy(message = text) }
            } catch (_: Exception) {
                _state.update { it.copy(message = FAILED) }
            } finally {
                _state.update { it.copy(saving = false) }
            }
        }
    }

    private companion object {
        const val FAILED = "저장하지 못했어요. 잠시 후 다시 시도해 주세요"
    }
}
