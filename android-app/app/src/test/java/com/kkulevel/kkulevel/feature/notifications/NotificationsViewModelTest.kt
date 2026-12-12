package com.kkulevel.kkulevel.feature.notifications

import com.kkulevel.kkulevel.feature.notifications.data.FakeNotificationRepository
import com.kkulevel.kkulevel.feature.notifications.data.NotificationItem
import com.kkulevel.kkulevel.feature.notifications.data.NotificationRepository
import com.kkulevel.kkulevel.navigation.KkuRoute
import com.kkulevel.kkulevel.push.pushDestination
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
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
import java.time.Clock
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class NotificationsViewModelTest {
    private val clock = Clock.fixed(Instant.parse("2026-12-10T03:00:00Z"), ZoneOffset.UTC)
    private val at = OffsetDateTime.now(clock)

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun item(
        id: Long,
        type: String = "result",
        appointmentId: Long? = id,
        read: Boolean = false,
    ) = NotificationItem(id, type, appointmentId, "t", "b$id", at.minusMinutes(id), if (read) at else null)

    private fun viewModel(vararg items: NotificationItem) =
        NotificationsViewModel(FakeNotificationRepository(clock, initial = items.toList())).also { it.load() }

    @Test
    fun `불러오면 목록이 채워지고 로딩이 끝난다`() {
        val vm = viewModel(item(1), item(2, read = true))

        assertFalse(vm.uiState.value.isLoading)
        assertEquals(listOf(1L, 2L), vm.uiState.value.items.map { it.id })
        assertTrue(vm.uiState.value.hasUnread)
    }

    @Test
    fun `알림이 없으면 빈 목록이다`() {
        val vm = viewModel()

        assertFalse(vm.uiState.value.isLoading)
        assertTrue(vm.uiState.value.items.isEmpty())
        assertFalse(vm.uiState.value.hasError)
    }

    @Test
    fun `불러오기가 실패하면 오류 상태가 되고 다시 시도하면 풀린다`() {
        val repo = FailingRepository()
        val vm = NotificationsViewModel(repo)
        vm.load()
        assertTrue(vm.uiState.value.hasError)
        assertFalse(vm.uiState.value.isLoading)

        repo.fail = false
        vm.load()

        assertFalse(vm.uiState.value.hasError)
        assertEquals(1, vm.uiState.value.items.size)
    }

    @Test
    fun `알림을 누르면 읽음 처리 뒤에 이동할 화면을 내보낸다`() =
        runTest {
            val vm = viewModel(item(7, type = "submitted"))

            vm.onItemClick(vm.uiState.value.items.single())

            assertEquals(NotificationTarget.Route(KkuRoute.LevelInput(7)), vm.openEvents.first())
            assertFalse(vm.uiState.value.items.single().isUnread)
        }

    @Test
    fun `type마다 푸시와 같은 화면으로 간다`() {
        assertEquals(pushDestination("level_input", "1")?.let(NotificationTarget::Route), item(1, "submitted").target)
        assertEquals(pushDestination("result", "2")?.let(NotificationTarget::Route), item(2, "result").target)
        assertEquals(pushDestination("feedback", "3")?.let(NotificationTarget::Route), item(3, "feedback_request").target)
        assertEquals(NotificationTarget.Route(KkuRoute.LevelInput(1)), item(1, "submitted").target)
        assertEquals(NotificationTarget.Route(KkuRoute.Result(2)), item(2, "result").target)
        assertEquals(NotificationTarget.Route(KkuRoute.Feedback(3)), item(3, "feedback_request").target)
    }

    @Test
    fun `친구 요청은 친구 화면으로 간다`() {
        assertEquals(NotificationTarget.Friends, item(4, "friend_request", appointmentId = null).target)
    }

    @Test
    fun `모르는 type은 갈 곳이 없고 눌러도 읽음 처리하지 않는다`() {
        val vm = viewModel(item(1, type = "something_new"))
        assertNull(vm.uiState.value.items.single().target)

        vm.onItemClick(vm.uiState.value.items.single())

        assertTrue(vm.uiState.value.items.single().isUnread)
    }

    @Test
    fun `appointment_id가 없거나 0 이하인 약속 알림은 갈 곳이 없다`() {
        for (type in listOf("submitted", "result", "feedback_request")) {
            for (id in listOf(null, 0L, -1L)) {
                assertNull("$type $id", item(1, type = type, appointmentId = id).target)
            }
        }
    }

    @Test
    fun `appointment_id가 잘못된 약속 알림은 눌러도 읽음 처리하지 않는다`() {
        for (id in listOf(null, 0L, -1L)) {
            val vm = viewModel(item(1, type = "result", appointmentId = id))

            vm.onItemClick(vm.uiState.value.items.single())

            assertTrue("$id", vm.uiState.value.items.single().isUnread)
        }
    }

    @Test
    fun `모두 읽음을 누르면 전부 읽음이 된다`() {
        val vm = viewModel(item(1), item(2), item(3, read = true))

        vm.onMarkAllRead()

        assertFalse(vm.uiState.value.hasUnread)
    }

    @Test
    fun `읽음 처리가 실패해도 이동은 한다`() =
        runTest {
            val repo = FailingRepository(failRefresh = false, failMarkRead = true)
            val vm = NotificationsViewModel(repo)
            vm.load()

            vm.onItemClick(vm.uiState.value.items.single())

            assertEquals(NotificationTarget.Route(KkuRoute.Result(1)), vm.openEvents.first())
        }

    @Test
    fun `같은 알림을 연달아 눌러도 이동은 한 번만 한다`() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            val repo = FailingRepository(failRefresh = false, markReadGate = gate)
            val vm = NotificationsViewModel(repo)
            vm.load()
            val events = mutableListOf<NotificationTarget>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.openEvents.toList(events) }

            val item = vm.uiState.value.items.single()
            vm.onItemClick(item)
            vm.onItemClick(item)
            gate.complete(Unit)

            assertEquals(listOf<NotificationTarget>(NotificationTarget.Route(KkuRoute.Result(1))), events)
        }

    @Test
    fun `모두 읽음이 실패하면 실패 알림을 내보낸다`() =
        runTest {
            val repo = FailingRepository(failRefresh = false, failMarkAll = true)
            val vm = NotificationsViewModel(repo)
            vm.load()

            vm.onMarkAllRead()

            assertEquals(Unit, vm.markAllReadFailed.first())
            assertTrue(vm.uiState.value.hasUnread)
        }

    private class FailingRepository(
        var failRefresh: Boolean = true,
        private val failMarkRead: Boolean = false,
        private val failMarkAll: Boolean = false,
        private val markReadGate: CompletableDeferred<Unit>? = null,
    ) : NotificationRepository {
        /** 테스트가 `fail = false`로 바꿔 다시 불러오게 해요 */
        var fail: Boolean
            get() = failRefresh
            set(value) {
                failRefresh = value
            }
        private val _items = MutableStateFlow<List<NotificationItem>?>(null)
        override val items: StateFlow<List<NotificationItem>?> = _items

        override suspend fun clearAccountState() {
            _items.value = null
        }

        override suspend fun refresh() {
            if (failRefresh) throw IllegalStateException("offline")
            _items.value = listOf(NotificationItem(1, "result", 1, "t", "b", OffsetDateTime.now()))
        }

        override suspend fun markRead(id: Long) {
            markReadGate?.await()
            if (failMarkRead) throw IllegalStateException("offline")
        }

        override suspend fun markAllRead() {
            if (failMarkAll) throw IllegalStateException("offline")
        }
    }
}
