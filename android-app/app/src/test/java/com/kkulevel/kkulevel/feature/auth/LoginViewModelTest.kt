package com.kkulevel.kkulevel.feature.auth

import com.kkulevel.kkulevel.MainDispatcherRule
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import kotlinx.coroutines.CompletableDeferred

class LoginViewModelTest {
    @get:Rule val mainDispatcher = MainDispatcherRule()

    private val session = FakeAuthSession()
    private val viewModel = LoginViewModel(session, FakeInvite())
    private val state get() = viewModel.state.value

    private fun fill(email: String = "a@b.co", password: String = "abcd1234") {
        viewModel.onEmailChange(email)
        viewModel.onPasswordChange(password)
    }

    @Test
    fun `이메일과 비밀번호를 다 넣어야 로그인 가능`() {
        assertFalse(state.canSubmitEmail)
        viewModel.onEmailChange("a@b.co")
        assertFalse(state.canSubmitEmail)
        viewModel.onPasswordChange("x")
        assertTrue(state.canSubmitEmail)
    }

    @Test
    fun `이메일 형식이 틀리면 요청을 보내지 않음`() {
        fill(email = "abc")
        viewModel.loginWithEmail()
        assertEquals("이메일 형식을 확인해 주세요", state.emailError)
        assertTrue(session.calls.isEmpty())
    }

    @Test
    fun `성공하면 목적지를 정하고 진행 중 표시를 끔`() {
        fill(email = " a@b.co ")
        viewModel.loginWithEmail()
        assertEquals(listOf("login a@b.co"), session.calls)
        assertEquals(AuthDestination.Home, state.destination)
        assertNull(state.pending)
    }

    @Test
    fun `진행 중에는 다시 보내지 않음`() {
        session.gate = CompletableDeferred()
        fill()
        viewModel.loginWithEmail()
        viewModel.loginWithEmail()
        assertEquals(LoginMethod.Email, state.pending)
        assertEquals(1, session.calls.size)
    }

    @Test
    fun `실패하면 안내 문구만 보이고 이동하지 않음`() {
        session.failure = ApiFailure("AUTH_INVALID_CREDENTIALS")
        fill()
        viewModel.loginWithEmail()
        assertEquals("이메일 또는 비밀번호가 맞지 않아요", state.message)
        assertNull(state.destination)
        assertNull(state.pending)
    }

    @Test
    fun `소셜 창을 닫으면 서버에 보내지 않고 안내도 없음`() {
        viewModel.loginWithSocial(SocialProvider.KAKAO) { throw SocialSignInCancelled() }
        assertTrue(session.calls.isEmpty())
        assertNull(state.message)
        assertNull(state.pending)
    }

    @Test
    fun `키가 없으면 준비 중 안내`() {
        viewModel.loginWithSocial(SocialProvider.KAKAO) {
            throw SocialSignInUnavailable(SocialProvider.KAKAO)
        }
        assertEquals("카카오 로그인은 준비 중이에요. 이메일로 로그인해 주세요", state.message)
        assertTrue(session.calls.isEmpty())
    }

    @Test
    fun `기기에 계정이 없으면 계정을 추가하라고 안내`() {
        viewModel.loginWithSocial(SocialProvider.GOOGLE) {
            throw SocialSignInNoAccount(SocialProvider.GOOGLE)
        }
        assertEquals("기기에 Google 계정을 추가해 주세요", state.message)
        assertTrue(session.calls.isEmpty())
        assertNull(state.pending)
    }

    @Test
    fun `카카오로 처음 가입하면 01-C`() {
        session.user = AuthUser(id = 2, nickname = null, onboarded = false, isNew = true)
        viewModel.loginWithSocial(SocialProvider.KAKAO) { SocialCredential("fake", "n") }
        assertEquals(listOf("oauth kakao"), session.calls)
        assertEquals(AuthDestination.Nickname, state.destination)
    }
}
