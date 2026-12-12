package com.kkulevel.kkulevel.feature.settings.account

import com.kkulevel.kkulevel.data.model.LoginType
import com.kkulevel.kkulevel.feature.settings.data.FakeSettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PasswordChangeViewModelTest {
    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun PasswordChangeViewModel.fill(
        current: String = FakeSettingsRepository.DEMO_PASSWORD,
        new: String = "newpassword2",
        confirm: String = new,
    ) {
        onCurrentPasswordChange(current)
        onNewPasswordChange(new)
        onConfirmPasswordChange(confirm)
    }

    @Test
    fun `저장은 지금 비밀번호, 가입과 같은 규칙의 새 비밀번호, 같은 확인값이 있어야 켜진다`() {
        val vm = PasswordChangeViewModel(FakeSettingsRepository())
        assertFalse(vm.uiState.value.canSave)

        vm.fill(current = "")
        assertFalse(vm.uiState.value.canSave)

        vm.fill(new = "short1")
        assertFalse("8자보다 짧아요", vm.uiState.value.canSave)

        vm.fill(new = "abcdefgh")
        assertFalse("숫자가 없어요", vm.uiState.value.canSave)

        vm.fill(new = "a1" + "가".repeat(23) + "bc")
        assertFalse("72바이트를 넘어요", vm.uiState.value.canSave)

        vm.fill(new = "a1".repeat(32))
        assertTrue(vm.uiState.value.canSave)

        vm.fill()
        assertTrue(vm.uiState.value.canSave)
    }

    @Test
    fun `새 비밀번호는 자르지 않고 64자를 넘으면 길이 규칙으로 막는다`() {
        val vm = PasswordChangeViewModel(FakeSettingsRepository())
        val long = "a1".repeat(35)
        vm.fill(new = long)

        assertEquals(long, vm.uiState.value.newPassword)
        assertEquals(long, vm.uiState.value.confirmPassword)
        assertEquals(NewPasswordError.LENGTH, vm.uiState.value.newPasswordError)
        assertFalse(vm.uiState.value.canSave)
    }

    @Test
    fun `새 비밀번호가 규칙에 안 맞으면 이유를 알리고 비어 있으면 알리지 않는다`() {
        val vm = PasswordChangeViewModel(FakeSettingsRepository())
        assertNull(vm.uiState.value.newPasswordError)

        val cases =
            mapOf(
                "short1" to NewPasswordError.LENGTH,
                "abcdefgh" to NewPasswordError.MIX,
                "12345678" to NewPasswordError.MIX,
                "a1" + "가".repeat(23) + "bc" to NewPasswordError.TOO_MANY_BYTES,
            )
        cases.forEach { (value, expected) ->
            vm.onNewPasswordChange(value)
            assertEquals(value, expected, vm.uiState.value.newPasswordError)
        }

        vm.onNewPasswordChange("newpassword2")
        assertNull(vm.uiState.value.newPasswordError)

        vm.onNewPasswordChange("")
        assertNull(vm.uiState.value.newPasswordError)
    }

    @Test
    fun `새 비밀번호가 지금 비밀번호와 같으면 저장이 꺼지고 새 비밀번호 칸에 알린다`() {
        val vm = PasswordChangeViewModel(FakeSettingsRepository())
        vm.fill(new = FakeSettingsRepository.DEMO_PASSWORD)

        assertEquals(NewPasswordError.SAME_AS_CURRENT, vm.uiState.value.newPasswordError)
        assertFalse(vm.uiState.value.canSave)

        vm.onCurrentPasswordChange("other-password1")
        assertNull(vm.uiState.value.newPasswordError)
        assertTrue(vm.uiState.value.canSave)
    }

    @Test
    fun `새 비밀번호 두 칸이 다르면 저장이 꺼지고 확인 칸에 알린다`() {
        val vm = PasswordChangeViewModel(FakeSettingsRepository())
        vm.fill(confirm = "")
        assertFalse("확인 칸이 비면 아직 알리지 않아요", vm.uiState.value.confirmMismatch)

        vm.onConfirmPasswordChange("newpassword3")
        assertTrue(vm.uiState.value.confirmMismatch)
        assertFalse(vm.uiState.value.canSave)

        vm.onConfirmPasswordChange("newpassword2")
        assertFalse(vm.uiState.value.confirmMismatch)
        assertTrue(vm.uiState.value.canSave)
    }

    @Test
    fun `성공하면 saved가 켜지고 저장소 비밀번호가 바뀐다`() =
        runTest {
            val repo = FakeSettingsRepository()
            val vm = PasswordChangeViewModel(repo)
            vm.fill()

            vm.onSave()
            assertTrue(vm.uiState.value.saving)
            advanceUntilIdle()

            assertTrue(vm.uiState.value.saved)
            assertFalse(vm.uiState.value.saving)
            assertEquals("newpassword2", repo.password)
        }

    @Test
    fun `지금 비밀번호가 틀리면 지금 비밀번호 칸에 알리고 고치면 풀린다`() =
        runTest {
            val repo = FakeSettingsRepository()
            val vm = PasswordChangeViewModel(repo)
            vm.fill(current = "wrong-password")

            vm.onSave()
            advanceUntilIdle()

            assertTrue(vm.uiState.value.wrongPassword)
            assertFalse(vm.uiState.value.saved)
            assertFalse(vm.uiState.value.canSave)
            assertEquals(FakeSettingsRepository.DEMO_PASSWORD, repo.password)

            vm.onCurrentPasswordChange(FakeSettingsRepository.DEMO_PASSWORD)
            assertFalse(vm.uiState.value.wrongPassword)
            assertTrue(vm.uiState.value.canSave)
        }

    @Test
    fun `소셜 계정이면 스낵바로 알린다`() =
        runTest {
            val vm = PasswordChangeViewModel(FakeSettingsRepository(loginType = LoginType.GOOGLE))
            vm.fill()

            vm.onSave()
            advanceUntilIdle()

            assertEquals(AccountMessage.NOT_EMAIL_ACCOUNT, vm.uiState.value.message)
            assertFalse(vm.uiState.value.saved)
        }
}
