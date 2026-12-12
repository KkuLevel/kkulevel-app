package com.kkulevel.kkulevel.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 진행 중인 로그인 방법. */
sealed interface LoginMethod {
    data object Email : LoginMethod

    data class Social(val provider: SocialProvider) : LoginMethod
}

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val emailError: String? = null,
    val pending: LoginMethod? = null,
    val message: String? = null,
    val destination: AuthDestination? = null,
) {
    val busy: Boolean get() = pending != null
    val canSubmitEmail: Boolean get() = !busy && email.isNotBlank() && password.isNotEmpty()
}

class LoginViewModel(
    private val session: AuthSession,
    private val invite: PendingInviteCode,
) : ViewModel() {
    private val _state = MutableStateFlow(LoginUiState())
    val state: StateFlow<LoginUiState> = _state.asStateFlow()

    fun onEmailChange(value: String) =
        _state.update { it.copy(email = value.take(AuthRules.EMAIL_MAX), emailError = null) }

    fun onPasswordChange(value: String) =
        _state.update { it.copy(password = value.take(AuthRules.PASSWORD_MAX)) }

    fun loginWithEmail() {
        val current = _state.value
        if (!current.canSubmitEmail) return
        val email = current.email.trim()
        if (!AuthRules.isEmail(email)) {
            _state.update { it.copy(emailError = "이메일 형식을 확인해 주세요") }
            return
        }
        login(LoginMethod.Email) { session.loginWithEmail(email, current.password) }
    }

    /** [signIn]은 Activity가 필요한 SDK 호출이라 화면이 넘겨요. */
    fun loginWithSocial(provider: SocialProvider, signIn: suspend () -> SocialCredential) {
        if (_state.value.busy) return
        login(LoginMethod.Social(provider)) { session.loginWithSocial(provider, signIn()) }
    }

    fun onForgotPassword() = show("비밀번호 찾기는 아직 준비 중이에요")

    fun onMessageShown() = _state.update { it.copy(message = null) }

    fun onNavigated() = _state.update { it.copy(destination = null) }

    private fun show(text: String) = _state.update { it.copy(message = text) }

    private fun login(method: LoginMethod, request: suspend () -> AuthUser) {
        _state.update { it.copy(pending = method, emailError = null, message = null) }
        viewModelScope.launch {
            try {
                val destination = destinationAfterLogin(request(), invite)
                _state.update { it.copy(destination = destination) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: SocialSignInCancelled) {
                // 사용자가 닫았어요
            } catch (e: SocialSignInNoAccount) {
                show("기기에 ${e.provider.label} 계정을 추가해 주세요")
            } catch (e: SocialSignInUnavailable) {
                show("${e.provider.label} 로그인은 준비 중이에요. 이메일로 로그인해 주세요")
            } catch (e: ApiFailure) {
                show(loginErrorText(e.code))
            } catch (_: Exception) {
                // SDK 오류 등. 내용은 보여 주지 않아요
                show("로그인하지 못했어요. 잠시 후 다시 시도해 주세요")
            } finally {
                _state.update { it.copy(pending = null) }
            }
        }
    }
}

fun loginErrorText(code: String): String =
    when (code) {
        "AUTH_INVALID_CREDENTIALS" -> "이메일 또는 비밀번호가 맞지 않아요"
        "AUTH_ID_TOKEN_INVALID" -> "로그인 정보를 확인하지 못했어요. 다시 시도해 주세요"
        "AUTH_PROVIDER_UNAVAILABLE" -> "로그인 서비스에 연결할 수 없어요. 잠시 후 다시 시도해 주세요"
        "RATE_LIMITED" -> "시도가 너무 많아요. 잠시 후 다시 시도해 주세요"
        ApiFailure.NETWORK, ApiFailure.TIMEOUT -> "인터넷 연결을 확인해 주세요"
        else -> "잠시 후 다시 시도해 주세요"
    }
