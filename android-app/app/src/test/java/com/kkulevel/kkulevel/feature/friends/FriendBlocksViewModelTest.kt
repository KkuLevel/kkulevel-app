package com.kkulevel.kkulevel.feature.friends

import com.kkulevel.kkulevel.feature.friends.data.FakeFriendRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class FriendBlocksViewModelTest {
    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `처음에 차단한 사람을 최신순으로 불러온다`() {
        val state = FriendBlocksViewModel(FakeFriendRepository()).uiState.value

        assertFalse(state.isLoading)
        assertEquals(listOf("준호", "유나"), state.blocked.map { it.nickname })
    }

    @Test
    fun `해제하면 확인 없이 행이 사라지고 모두 풀면 빈 목록이 된다`() {
        val vm = FriendBlocksViewModel(FakeFriendRepository())
        vm.onUnblock(31)
        assertEquals(listOf("유나"), vm.uiState.value.blocked.map { it.nickname })

        vm.onUnblock(30)
        assertTrue(vm.uiState.value.blocked.isEmpty())
        assertTrue(vm.uiState.value.pendingUserIds.isEmpty())
        assertNull(vm.uiState.value.actionError)
    }

    @Test
    fun `해제를 연달아 누르면 한 번만 보내고 처리 중에는 알약을 막는다`() {
        val repo = TestFriendRepository().apply { gate = CompletableDeferred() }
        val vm = FriendBlocksViewModel(repo)
        vm.onUnblock(31)
        vm.onUnblock(31)
        assertEquals(1, repo.unblockCalls)
        assertEquals(setOf(31L), vm.uiState.value.pendingUserIds)

        repo.gate!!.complete(Unit)
        assertTrue(vm.uiState.value.pendingUserIds.isEmpty())
        assertEquals(1, vm.uiState.value.blocked.size)
    }

    @Test
    fun `해제가 실패하면 행을 두고 실패를 알린다`() {
        val repo = TestFriendRepository()
        val vm = FriendBlocksViewModel(repo)
        repo.failMutation = true
        vm.onUnblock(31)

        assertEquals(2, vm.uiState.value.blocked.size)
        assertEquals(UnblockError.Failed, vm.uiState.value.actionError)
        assertTrue(vm.uiState.value.pendingUserIds.isEmpty())

        vm.onActionErrorShown()
        assertNull(vm.uiState.value.actionError)
    }

    @Test
    fun `해제도 다시 받기도 실패하면 행을 두고 실패를 알린다`() {
        val repo = TestFriendRepository()
        val vm = FriendBlocksViewModel(repo)
        repo.failMutation = true
        repo.failLoad = true
        vm.onUnblock(31)

        assertEquals(listOf(31L, 30L), vm.uiState.value.blocked.map { it.userId })
        assertEquals(UnblockError.Failed, vm.uiState.value.actionError)
        assertTrue(vm.uiState.value.pendingUserIds.isEmpty())
        assertFalse(vm.uiState.value.loadFailed)
    }

    @Test
    fun `이미 풀린 사람을 해제하면 그렇다고 알리고 다시 받은 목록에서 행이 사라진다`() =
        runTest {
            val fake = FakeFriendRepository()
            val vm = FriendBlocksViewModel(fake)
            // 다른 기기에서 먼저 풀었어요
            fake.unblock(31)
            vm.onUnblock(31)

            assertEquals(UnblockError.AlreadyUnblocked, vm.uiState.value.actionError)
            assertEquals(listOf(30L), vm.uiState.value.blocked.map { it.userId })
        }

    @Test
    fun `다시 보일 때 목록을 새로 받고 처음 불러오는 중이거나 실패 화면이면 건너뛴다`() =
        runTest {
            val fake = FakeFriendRepository()
            val vm = FriendBlocksViewModel(fake)
            fake.blockFriend(12)
            vm.onStart()
            assertEquals(listOf("민지", "준호", "유나"), vm.uiState.value.blocked.map { it.nickname })

            val repo = TestFriendRepository().apply { failLoad = true }
            val failed = FriendBlocksViewModel(repo)
            repo.failLoad = false
            failed.onStart()
            assertTrue(failed.uiState.value.loadFailed)
            assertTrue(failed.uiState.value.blocked.isEmpty())
        }

    @Test
    fun `다시 보일 때 다시 받기가 실패하면 보던 목록을 둔다`() {
        val repo = TestFriendRepository()
        val vm = FriendBlocksViewModel(repo)
        repo.failLoad = true
        vm.onStart()

        assertEquals(2, vm.uiState.value.blocked.size)
        assertFalse(vm.uiState.value.loadFailed)
        assertNull(vm.uiState.value.actionError)
    }

    @Test
    fun `불러오기가 실패하면 loadFailed가 켜지고 다시 시도하면 풀린다`() {
        val repo = TestFriendRepository().apply { failLoad = true }
        val vm = FriendBlocksViewModel(repo)
        assertTrue(vm.uiState.value.loadFailed)

        repo.failLoad = false
        vm.load()
        assertFalse(vm.uiState.value.loadFailed)
        assertEquals(2, vm.uiState.value.blocked.size)
    }

    @Test
    fun `09에서 차단한 사람이 09-B 맨 위에 보이고 해제해도 친구 목록에는 돌아오지 않는다`() {
        val repo = FakeFriendRepository()
        val friends = FriendsViewModel(repo)
        val minji = friends.uiState.value.friends.first { it.nickname == "민지" }
        friends.onBlockClick(minji)
        friends.onConfirm()

        val blocks = FriendBlocksViewModel(repo)
        assertEquals(listOf("민지", "준호", "유나"), blocks.uiState.value.blocked.map { it.nickname })

        blocks.onUnblock(minji.userId)
        // 09로 돌아오면 다시 받은 목록에도 민지는 없어요
        friends.onRefreshRetry()
        assertTrue(friends.uiState.value.friends.none { it.userId == minji.userId })
        assertTrue(blocks.uiState.value.blocked.none { it.userId == minji.userId })
    }

    @Test
    fun `차단 날짜는 기기 시간대의 월과 일로 바꾸고 읽지 못하면 null이다`() {
        val seoul = ZoneId.of("Asia/Seoul")
        assertEquals(LocalDate.of(2026, 11, 30), blockedDate("2026-11-30T21:00:00+09:00", seoul))
        assertEquals(LocalDate.of(2026, 12, 1), blockedDate("2026-11-30T15:30:00Z", seoul))
        assertNull(blockedDate("어제", seoul))
    }
}
