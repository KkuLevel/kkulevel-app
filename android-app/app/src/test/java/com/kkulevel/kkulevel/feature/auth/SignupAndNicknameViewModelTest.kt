package com.kkulevel.kkulevel.feature.auth

import com.kkulevel.kkulevel.MainDispatcherRule
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue

class SignupViewModelTest {
    @get:Rule val mainDispatcher = MainDispatcherRule()

    private val session = FakeAuthSession()
    private val viewModel = SignupViewModel(session)
    private val state get() = viewModel.state.value

    private fun fill() {
        viewModel.onEmailChange("a@b.co")
        viewModel.onPasswordChange("abcd1234")
        viewModel.onPasswordConfirmChange("abcd1234")
        viewModel.onNicknameChange("꾸밈초보")
        viewModel.onAgreedChange(true)
        viewModel.onAgeConfirmedChange(true)
    }

    @Test
    fun `약관까지 채워야 가입 가능`() {
        fill()
        viewModel.onAgreedChange(false)
        assertFalse(state.canSubmit)
        viewModel.onAgreedChange(true)
        assertTrue(state.canSubmit)
    }

    @Test
    fun `만 14세 이상 확인을 체크하지 않으면 가입 버튼이 꺼지고 가입 요청도 보내지 않음`() {
        fill()
        viewModel.onAgeConfirmedChange(false)
        assertFalse(state.canSubmit)
        viewModel.submit()
        assertTrue(session.calls.isEmpty())

        viewModel.onAgeConfirmedChange(true)
        assertTrue(state.canSubmit)
    }

    @Test
    fun `만 14세 확인만 체크하고 약관에 동의하지 않으면 가입 버튼이 꺼짐`() {
        fill()
        viewModel.onAgreedChange(false)
        viewModel.onAgeConfirmedChange(true)
        assertFalse(state.canSubmit)
        viewModel.submit()
        assertTrue(session.calls.isEmpty())
    }

    @Test
    fun `가입하면 02-0으로`() {
        fill()
        viewModel.submit()
        assertEquals(AuthDestination.OnboardingIntro, state.destination)
    }

    @Test
    fun `64자를 넘는 비밀번호는 일부만 저장하지 않고 가입을 막음`() {
        fill()
        val password = "Abcd1234" + "a".repeat(57)
        viewModel.onPasswordChange(password)
        viewModel.onPasswordConfirmChange(password)

        assertFalse(state.canSubmit)
        viewModel.submit()
        assertTrue(session.calls.isEmpty())
    }

    @Test
    fun `닉네임은 공백을 뺀 길이로 검증하고 그대로 저장`() {
        fill()
        viewModel.onNicknameChange("  12345678901  ")
        assertFalse(state.canSubmit)
        viewModel.onNicknameChange("  1234567890  ")
        assertTrue(state.canSubmit)
        viewModel.submit()
        assertEquals(listOf("signup a@b.co 1234567890"), session.calls)
    }

    @Test
    fun `이미 가입한 이메일이면 이메일 칸에 표시하고, 고치면 지움`() {
        session.failure = ApiFailure("AUTH_EMAIL_TAKEN")
        fill()
        viewModel.submit()
        assertEquals("이미 가입한 이메일이에요", state.emailError)
        assertFalse(state.canSubmit)
        viewModel.onEmailChange("c@d.co")
        assertNull(state.emailError)
        assertTrue(state.canSubmit)
    }
}

class NicknameViewModelTest {
    @get:Rule val mainDispatcher = MainDispatcherRule()

    private val session = FakeAuthSession()
    private val viewModel = NicknameViewModel(session, FakeInvite())
    private val state get() = viewModel.state.value

    private fun submit() {
        viewModel.onNicknameChange(" 꾸밈 ")
        viewModel.onAgreedChange(true)
        viewModel.onAgeConfirmedChange(true)
        viewModel.submit()
    }

    @Test
    fun `약관 동의와 만 14세 확인을 모두 체크해야 다음 버튼이 켜짐`() {
        viewModel.onNicknameChange("꾸밈")
        assertFalse(state.canSubmit)
        viewModel.onAgreedChange(true)
        assertFalse(state.canSubmit)
        viewModel.submit()
        assertTrue(session.calls.isEmpty())

        viewModel.onAgeConfirmedChange(true)
        assertTrue(state.canSubmit)
        viewModel.onAgreedChange(false)
        assertFalse(state.canSubmit)
    }

    @Test
    fun `공백을 지워 저장하고, 온보딩 전이면 02-0`() {
        session.user = AuthUser(id = 2, nickname = "꾸밈", onboarded = false)
        submit()
        assertEquals(listOf("nickname 꾸밈"), session.calls)
        assertEquals(AuthDestination.OnboardingIntro, state.destination)
    }

    @Test
    fun `닉네임은 공백을 뺀 전체 길이로 검증`() {
        session.user = AuthUser(id = 2, nickname = "1234567890", onboarded = false)
        viewModel.onAgreedChange(true)
        viewModel.onAgeConfirmedChange(true)
        viewModel.onNicknameChange("  12345678901  ")
        assertFalse(state.canSubmit)
        viewModel.submit()
        assertTrue(session.calls.isEmpty())

        viewModel.onNicknameChange("  1234567890  ")
        assertTrue(state.canSubmit)
        viewModel.submit()
        assertEquals(listOf("nickname 1234567890"), session.calls)
        assertEquals(AuthDestination.OnboardingIntro, state.destination)
    }

    @Test
    fun `뒤로 가기 안내를 표시하고 다른 화면으로 이동하지 않음`() {
        viewModel.onBackBlocked()
        assertEquals("닉네임을 정하고 약관에 동의하면 다음으로 넘어가요", state.message)
        assertNull(state.destination)
        assertTrue(session.calls.isEmpty())
    }

    @Test
    fun `온보딩을 마친 사람은 홈`() {
        submit()
        assertEquals(AuthDestination.Home, state.destination)
    }

    @Test
    fun `INVALID_REQUEST면 닉네임 문구`() {
        session.failure = ApiFailure("INVALID_REQUEST")
        submit()
        assertEquals("사용할 수 없는 닉네임이에요. 다른 닉네임을 입력해 주세요", state.message)
        assertNull(state.destination)
        assertFalse(state.saving)
    }
}
