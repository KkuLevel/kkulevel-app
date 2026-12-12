package com.kkulevel.kkulevel.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SignupUiState(
    val email: String = "",
    val password: String = "",
    val passwordConfirm: String = "",
    val nickname: String = "",
    val agreed: Boolean = false,
    val ageConfirmed: Boolean = false,
    val saving: Boolean = false,
    /** 서버가 알려 준 "이미 가입한 이메일". 이메일을 고치면 지워요. */
    val emailTaken: Boolean = false,
    val message: String? = null,
    val destination: AuthDestination? = null,
) {
    val emailError: String?
        get() = when {
            emailTaken -> "이미 가입한 이메일이에요"
            email.isBlank() || AuthRules.isEmail(email.trim()) -> null
            else -> "이메일 형식을 확인해 주세요"
        }

    val passwordError: String?
        get() = when {
            password.isEmpty() || AuthRules.isPassword(password) -> null
            !AuthRules.fitsPasswordBytes(password) -> "비밀번호가 너무 길어요. 조금 줄여 주세요"
            else -> "8~64자로 영문과 숫자를 섞어 주세요"
        }

    val confirmError: String?
        get() = if (passwordConfirm.isEmpty() || passwordConfirm == password) null else "비밀번호가 같지 않아요"

    val nicknameError: String?
        get() = if (nickname.isBlank() || AuthRules.isNickname(nickname)) null else "2~10자로 입력해 주세요"

    val canSubmit: Boolean
        get() = !saving && !emailTaken && agreed && ageConfirmed &&
            AuthRules.isEmail(email.trim()) &&
            AuthRules.isPassword(password) &&
            passwordConfirm == password &&
            AuthRules.isNickname(nickname)
}

class SignupViewModel(private val session: AuthSession) : ViewModel() {
    private val _state = MutableStateFlow(SignupUiState())
    val state: StateFlow<SignupUiState> = _state.asStateFlow()

    fun onEmailChange(value: String) =
        _state.update { it.copy(email = value.take(AuthRules.EMAIL_MAX), emailTaken = false) }

    fun onPasswordChange(value: String) =
        _state.update { it.copy(password = value) }

    fun onPasswordConfirmChange(value: String) =
        _state.update { it.copy(passwordConfirm = value) }

    fun onNicknameChange(value: String) =
        _state.update { it.copy(nickname = value) }

    fun onAgreedChange(value: Boolean) = _state.update { it.copy(agreed = value) }

    fun onAgeConfirmedChange(value: Boolean) = _state.update { it.copy(ageConfirmed = value) }

    fun onMessageShown() = _state.update { it.copy(message = null) }

    fun onNavigated() = _state.update { it.copy(destination = null) }

    fun submit() {
        val current = _state.value
        if (!current.canSubmit) return
        _state.update { it.copy(saving = true, message = null) }
        viewModelScope.launch {
            try {
                session.signup(current.email.trim(), current.password, current.nickname.trim())
                _state.update { it.copy(destination = AuthDestination.OnboardingIntro) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiFailure) {
                _state.update {
                    when (e.code) {
                        "AUTH_EMAIL_TAKEN" -> it.copy(emailTaken = true)
                        "INVALID_REQUEST" -> it.copy(message = "입력한 내용을 다시 확인해 주세요")
                        ApiFailure.NETWORK, ApiFailure.TIMEOUT -> it.copy(message = "인터넷 연결을 확인해 주세요")
                        else -> it.copy(message = FAILED)
                    }
                }
            } catch (_: Exception) {
                _state.update { it.copy(message = FAILED) }
            } finally {
                _state.update { it.copy(saving = false) }
            }
        }
    }

    private companion object {
        const val FAILED = "가입하지 못했어요. 잠시 후 다시 시도해 주세요"
    }
}
