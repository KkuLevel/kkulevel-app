package com.kkulevel.kkulevel.feature.settings.account

import com.kkulevel.kkulevel.feature.settings.data.FakeSettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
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
class EmailChangeViewModelTest {
    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.loaded(repo: FakeSettingsRepository = FakeSettingsRepository()): EmailChangeViewModel {
        val vm = EmailChangeViewModel(repo)
        advanceUntilIdle()
        return vm
    }

    private fun EmailChangeViewModel.fill(
        email: String = "new@example.com",
        password: String = FakeSettingsRepository.DEMO_PASSWORD,
    ) {
        onNewEmailChange(email)
        onPasswordChange(password)
    }

    @Test
    fun `지금 이메일을 불러온다`() =
        runTest {
            val vm = loaded()

            assertFalse(vm.uiState.value.isLoading)
            assertEquals(FakeSettingsRepository.DEMO_EMAIL, vm.uiState.value.currentEmail)
        }

    @Test
    fun `불러오기가 실패하면 loadFailed가 켜지고 저장은 꺼진다`() =
        runTest {
            val repo = FakeSettingsRepository().apply { shouldFail = true }
            val vm = loaded(repo)
            vm.fill()

            assertTrue(vm.uiState.value.loadFailed)
            assertFalse(vm.uiState.value.canSave)
        }

    @Test
    fun `저장은 이메일 형식과 비밀번호를 모두 채워야 켜진다`() =
        runTest {
            val vm = loaded()
            assertFalse(vm.uiState.value.canSave)

            vm.fill(email = "not-an-email")
            assertFalse(vm.uiState.value.canSave)

            vm.fill(password = "")
            assertFalse(vm.uiState.value.canSave)

            vm.fill(email = " MINJI@example.com ")
            assertFalse("지금 이메일과 같으면 꺼져요", vm.uiState.value.canSave)

            vm.fill()
            assertTrue(vm.uiState.value.canSave)
        }

    @Test
    fun `성공하면 saved가 켜지고 저장소 이메일이 바뀐다`() =
        runTest {
            val repo = FakeSettingsRepository()
            val vm = loaded(repo)
            vm.fill(email = " new@example.com ")

            vm.onSave()
            assertTrue(vm.uiState.value.saving)
            advanceUntilIdle()

            assertTrue(vm.uiState.value.saved)
            assertFalse(vm.uiState.value.saving)
            assertEquals("new@example.com", repo.email)

            vm.onSavedHandled()
            assertFalse(vm.uiState.value.saved)
        }

    @Test
    fun `비밀번호가 틀리면 비밀번호 칸에 알리고 고치면 풀린다`() =
        runTest {
            val vm = loaded()
            vm.fill(password = "wrong-password")

            vm.onSave()
            advanceUntilIdle()

            assertTrue(vm.uiState.value.wrongPassword)
            assertFalse(vm.uiState.value.saved)
            assertNull(vm.uiState.value.message)
            assertFalse(vm.uiState.value.canSave)

            vm.onPasswordChange(FakeSettingsRepository.DEMO_PASSWORD)
            assertFalse(vm.uiState.value.wrongPassword)
            assertTrue(vm.uiState.value.canSave)
        }

    @Test
    fun `이미 가입된 이메일이면 새 이메일 칸에 알리고 고치면 풀린다`() =
        runTest {
            val vm = loaded()
            vm.fill(email = FakeSettingsRepository.TAKEN_EMAIL)

            vm.onSave()
            advanceUntilIdle()

            assertTrue(vm.uiState.value.emailTaken)
            assertFalse(vm.uiState.value.saved)
            assertFalse(vm.uiState.value.canSave)

            vm.onNewEmailChange("other@example.com")
            assertFalse(vm.uiState.value.emailTaken)
            assertTrue(vm.uiState.value.canSave)
        }

    @Test
    fun `그 밖의 실패는 스낵바 메시지로 알린다`() =
        runTest {
            val repo = FakeSettingsRepository()
            val vm = loaded(repo)
            vm.fill()
            repo.shouldFail = true

            vm.onSave()
            advanceUntilIdle()

            assertEquals(AccountMessage.FAILED, vm.uiState.value.message)
            assertFalse(vm.uiState.value.saving)
            vm.onMessageShown()
            assertNull(vm.uiState.value.message)
        }

    @Test
    fun `서버 에러 코드를 메시지로 바꾼다`() {
        assertEquals(AccountMessage.NOT_EMAIL_ACCOUNT, accountMessageFor("AUTH_NOT_EMAIL_ACCOUNT"))
        assertEquals(AccountMessage.INVALID_REQUEST, accountMessageFor("INVALID_REQUEST"))
        assertEquals(AccountMessage.NETWORK, accountMessageFor("NETWORK_ERROR"))
        assertEquals(AccountMessage.NETWORK, accountMessageFor("TIMEOUT"))
        assertEquals(AccountMessage.FAILED, accountMessageFor("HTTP_500"))
    }
}
