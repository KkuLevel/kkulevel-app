package com.kkulevel.kkulevel.feature.settings

import com.kkulevel.kkulevel.data.model.LoginType
import com.kkulevel.kkulevel.feature.settings.data.FakeSettingsRepository
import com.kkulevel.kkulevel.feature.settings.data.NotificationKey
import com.kkulevel.kkulevel.feature.settings.data.NotificationSettings
import com.kkulevel.kkulevel.feature.settings.data.NotificationSettingsPatch
import com.kkulevel.kkulevel.feature.settings.data.SettingsRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `불러오면 서버 값과 계정 구역 표시가 채워진다`() =
        runTest {
            val vm = SettingsViewModel(FakeSettingsRepository(loginType = LoginType.EMAIL))
            advanceUntilIdle()

            val state = vm.uiState.value
            assertFalse(state.isLoading)
            assertTrue(state.notifications.appointmentInvite)
            assertFalse(state.notifications.marketing)
            assertTrue(state.showAccountSection)
        }

    @Test
    fun `소셜 로그인 계정은 계정 구역을 숨긴다`() =
        runTest {
            val vm = SettingsViewModel(FakeSettingsRepository(loginType = LoginType.KAKAO))
            advanceUntilIdle()

            assertFalse(vm.uiState.value.showAccountSection)
        }

    @Test
    fun `로그인 방식만 못 읽으면 토글은 보이고 계정 구역만 숨긴다`() =
        runTest {
            val base = FakeSettingsRepository()
            val repo =
                object : SettingsRepository by base {
                    override suspend fun getLoginType(): LoginType = throw RuntimeException("fail")
                }
            val vm = SettingsViewModel(repo)
            advanceUntilIdle()

            assertFalse(vm.uiState.value.loadFailed)
            assertFalse(vm.uiState.value.isLoading)
            assertFalse(vm.uiState.value.showAccountSection)
        }

    @Test
    fun `불러오기가 실패하면 loadFailed가 켜지고 다시 불러오면 풀린다`() =
        runTest {
            val repo = FakeSettingsRepository().apply { shouldFail = true }
            val vm = SettingsViewModel(repo)
            advanceUntilIdle()
            assertTrue(vm.uiState.value.loadFailed)

            repo.shouldFail = false
            vm.load()
            advanceUntilIdle()
            assertFalse(vm.uiState.value.loadFailed)
        }

    @Test
    fun `토글은 요청 전에 먼저 바뀌고 성공하면 저장소에도 반영된다`() =
        runTest {
            val repo = FakeSettingsRepository()
            val vm = SettingsViewModel(repo)
            advanceUntilIdle()

            vm.onToggle(NotificationKey.MARKETING, true)
            assertTrue(vm.uiState.value.notifications.marketing)
            assertTrue(NotificationKey.MARKETING in vm.uiState.value.pendingKeys)

            advanceUntilIdle()
            assertTrue(vm.uiState.value.pendingKeys.isEmpty())
            assertTrue(repo.getNotificationSettings().marketing)
        }

    @Test
    fun `토글이 실패하면 되돌리고 메시지를 띄운다`() =
        runTest {
            val repo = FakeSettingsRepository()
            val vm = SettingsViewModel(repo)
            advanceUntilIdle()
            repo.shouldFail = true

            vm.onToggle(NotificationKey.RESULT, false)
            assertFalse(vm.uiState.value.notifications.result)
            advanceUntilIdle()

            assertTrue(vm.uiState.value.notifications.result)
            assertEquals(SettingsMessage.TOGGLE_FAILED, vm.uiState.value.message)
            assertTrue(vm.uiState.value.pendingKeys.isEmpty())

            vm.onMessageShown()
            assertNull(vm.uiState.value.message)
        }

    @Test
    fun `요청 중인 토글의 탭은 무시하고 다른 토글은 받는다`() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            val calls = mutableListOf<NotificationSettingsPatch>()
            val repo =
                object : SettingsRepository {
                    var current = NotificationSettings()

                    override suspend fun getNotificationSettings() = current

                    override suspend fun updateNotificationSettings(patch: NotificationSettingsPatch): NotificationSettings {
                        calls += patch
                        gate.await()
                        current =
                            current.copy(
                                marketing = patch.marketing ?: current.marketing,
                                result = patch.result ?: current.result,
                            )
                        return current
                    }

                    override suspend fun getLoginType() = LoginType.EMAIL
                }
            val vm = SettingsViewModel(repo)
            advanceUntilIdle()

            vm.onToggle(NotificationKey.MARKETING, true)
            vm.onToggle(NotificationKey.MARKETING, false)
            vm.onToggle(NotificationKey.RESULT, false)
            advanceUntilIdle()
            assertEquals(2, calls.size)
            assertTrue(vm.uiState.value.notifications.marketing)

            gate.complete(Unit)
            advanceUntilIdle()
            assertTrue(vm.uiState.value.notifications.marketing)
            assertFalse(vm.uiState.value.notifications.result)
            assertTrue(vm.uiState.value.pendingKeys.isEmpty())
        }

    @Test
    fun `PATCH 본문에는 바뀐 키만 들어간다`() {
        val json = Json.encodeToString(NotificationSettingsPatch.of(NotificationKey.FEEDBACK_REQUEST, false))
        assertEquals("""{"feedback_request":false}""", json)
    }

    @Test
    fun `응답 JSON을 모델로 읽는다`() {
        val parsed =
            Json.decodeFromString<NotificationSettings>(
                """{"appointment_invite":true,"result":true,"feedback_request":true,"marketing":false}""",
            )
        assertEquals(NotificationSettings(), parsed)
    }
}
