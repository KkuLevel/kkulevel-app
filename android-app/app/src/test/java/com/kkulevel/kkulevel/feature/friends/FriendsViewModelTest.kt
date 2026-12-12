package com.kkulevel.kkulevel.feature.friends

import com.kkulevel.kkulevel.feature.friends.data.FakeFriendRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FriendsViewModelTest {
    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = FriendsViewModel(FakeFriendRepository())

    private fun FriendsViewModel.add(code: String) {
        onAddClick()
        onAddCodeChange(code)
        onAddSubmit()
    }

    @Test
    fun `처음에 친구와 받은 요청과 내 코드를 불러온다`() {
        val state = viewModel().uiState.value

        assertFalse(state.isLoading)
        assertEquals(4, state.friends.size)
        assertEquals(1, state.requests.size)
        assertEquals("KKUMEABC", state.myFriendCode)
    }

    @Test
    fun `코드로 추가하면 요청을 보냈다고 알리고 창이 닫히며 상대가 수락하기 전에는 목록에 없다`() {
        val vm = viewModel()
        vm.add("suah3456")

        assertNull(vm.uiState.value.addDialog)
        assertEquals(AddFriendNotice.Requested, vm.uiState.value.addNotice)
        assertTrue(vm.uiState.value.friends.none { it.nickname == "수아" })

        vm.onAddNoticeShown()
        assertNull(vm.uiState.value.addNotice)
    }

    @Test
    fun `같은 코드로 다시 요청하면 이미 보냈다는 오류를 보인다`() {
        val vm = viewModel()
        vm.add("SUAH3456")
        vm.add("SUAH3456")

        assertEquals(AddFriendError.RequestExists, vm.uiState.value.addDialog?.error)
    }

    @Test
    fun `나에게 요청을 보낸 사람의 코드를 넣으면 바로 친구가 된다`() {
        val vm = viewModel()
        vm.add("JHUN2345")

        assertEquals(AddFriendNotice.BecameFriends, vm.uiState.value.addNotice)
        assertTrue(vm.uiState.value.friends.any { it.nickname == "지훈" })
        assertTrue(vm.uiState.value.requests.isEmpty())
    }

    @Test
    fun `데모 코드는 요청을 보내면 상대가 바로 수락해 목록에 보인다`() {
        val vm = viewModel()
        vm.add("ynwu2048")

        assertEquals(AddFriendNotice.BecameFriends, vm.uiState.value.addNotice)
        assertTrue(vm.uiState.value.friends.any { it.nickname == "연우" })
    }

    @Test
    fun `없는 코드는 창에 오류를 보인다`() {
        val vm = viewModel()
        vm.add("NOPE")

        assertEquals(AddFriendError.NotFound, vm.uiState.value.addDialog?.error)
        assertEquals(4, vm.uiState.value.friends.size)
    }

    @Test
    fun `내 코드와 이미 친구인 코드는 오류를 보인다`() {
        val vm = viewModel()
        vm.add("KKUMEABC")
        assertEquals(AddFriendError.Self, vm.uiState.value.addDialog?.error)

        vm.onAddCodeChange("MINJ2345")
        vm.onAddSubmit()
        assertEquals(AddFriendError.AlreadyFriend, vm.uiState.value.addDialog?.error)
    }

    @Test
    fun `수락하면 요청이 친구로 옮겨 가고 거절하면 요청만 사라진다`() {
        val vm = viewModel()
        vm.onAccept(1)
        assertTrue(vm.uiState.value.requests.isEmpty())
        assertEquals(5, vm.uiState.value.friends.size)

        val other = viewModel()
        other.onDecline(1)
        assertTrue(other.uiState.value.requests.isEmpty())
        assertEquals(4, other.uiState.value.friends.size)
    }

    @Test
    fun `삭제는 확인한 뒤에 친구를 지운다`() {
        val vm = viewModel()
        val friend = vm.uiState.value.friends.first()
        vm.onDeleteClick(friend)
        assertEquals(4, vm.uiState.value.friends.size)

        vm.onConfirm()
        assertEquals(3, vm.uiState.value.friends.size)
        assertNull(vm.uiState.value.confirm)
    }

    @Test
    fun `확인 창을 닫으면 아무것도 바뀌지 않는다`() {
        val vm = viewModel()
        vm.onBlockClick(vm.uiState.value.friends.first())
        vm.onConfirmDismiss()

        assertEquals(4, vm.uiState.value.friends.size)
        assertNull(vm.uiState.value.confirm)
    }

    @Test
    fun `차단하면 친구가 사라지고 그 코드로 다시 추가할 수 없다`() {
        val vm = viewModel()
        vm.onBlockClick(vm.uiState.value.friends.first { it.nickname == "민지" })
        vm.onConfirm()
        assertEquals(3, vm.uiState.value.friends.size)

        vm.add("MINJ2345")
        assertEquals(AddFriendError.NotFound, vm.uiState.value.addDialog?.error)
    }

    @Test
    fun `검색어로 친구와 요청을 거른다`() {
        val vm = viewModel()
        vm.onQueryChange("민")
        assertEquals(listOf("민지"), vm.uiState.value.visibleFriends.map { it.nickname })
        assertTrue(vm.uiState.value.visibleRequests.isEmpty())

        vm.onQueryChange("없는이름")
        assertTrue(vm.uiState.value.visibleFriends.isEmpty())
        assertTrue(vm.uiState.value.isSearching)
    }

    @Test
    fun `불러오기가 실패하면 loadFailed가 켜지고 다시 시도하면 풀린다`() {
        val repo = TestFriendRepository().apply { failLoad = true }
        val vm = FriendsViewModel(repo)
        assertTrue(vm.uiState.value.loadFailed)
        assertFalse(vm.uiState.value.isLoading)

        repo.failLoad = false
        vm.load()
        assertFalse(vm.uiState.value.loadFailed)
        assertEquals(4, vm.uiState.value.friends.size)
    }

    @Test
    fun `변경이 실패하면 actionFailed가 켜지고 목록은 그대로다`() {
        val repo = TestFriendRepository()
        val vm = FriendsViewModel(repo)
        repo.failMutation = true
        vm.onDeleteClick(vm.uiState.value.friends.first())
        vm.onConfirm()

        assertTrue(vm.uiState.value.actionFailed)
        assertEquals(4, vm.uiState.value.friends.size)
        vm.onActionFailedShown()
        assertFalse(vm.uiState.value.actionFailed)
    }

    @Test
    fun `변경은 됐고 다시 받기만 실패하면 실패로 알리지 않는다`() {
        val repo = TestFriendRepository()
        val vm = FriendsViewModel(repo)
        repo.failLoad = true
        vm.onDecline(1)

        assertFalse(vm.uiState.value.actionFailed)
    }

    @Test
    fun `추가 중 네트워크 오류는 창에 오류로 보이고 다시 누를 수 있다`() {
        val repo = TestFriendRepository().apply { failAdd = true }
        val vm = FriendsViewModel(repo)
        vm.add("SUAH3456")

        val dialog = vm.uiState.value.addDialog
        assertEquals(AddFriendError.Network, dialog?.error)
        assertFalse(dialog!!.isSubmitting)
    }

    @Test
    fun `추가 중에 다시 누르면 요청을 한 번만 보낸다`() {
        val repo = TestFriendRepository().apply { gate = CompletableDeferred() }
        val vm = FriendsViewModel(repo)
        vm.add("SUAH3456")
        vm.onAddSubmit()
        assertEquals(1, repo.addCalls)
        assertTrue(vm.uiState.value.addDialog!!.isSubmitting)

        repo.gate!!.complete(Unit)
        assertNull(vm.uiState.value.addDialog)
    }

    @Test
    fun `추가 중에 닫았다 다시 열면 옛 요청이 새 창에 영향을 주지 않는다`() {
        val repo = TestFriendRepository().apply { gate = CompletableDeferred() }
        val vm = FriendsViewModel(repo)
        vm.add("SUAH3456")
        vm.onAddDismiss()
        vm.onAddClick()
        repo.gate!!.complete(Unit)

        assertEquals(AddFriendDialogState(), vm.uiState.value.addDialog)
        assertEquals(4, vm.uiState.value.friends.size)
    }

    @Test
    fun `수락을 연달아 누르면 한 번만 보내고 끝나면 버튼이 다시 열린다`() {
        val repo = TestFriendRepository().apply { gate = CompletableDeferred() }
        val vm = FriendsViewModel(repo)
        vm.onAccept(1)
        vm.onAccept(1)
        assertEquals(1, repo.acceptCalls)
        assertEquals(setOf(1L), vm.uiState.value.pendingRequestIds)

        repo.gate!!.complete(Unit)
        assertTrue(vm.uiState.value.pendingRequestIds.isEmpty())
        assertEquals(5, vm.uiState.value.friends.size)
    }

    @Test
    fun `수락은 됐고 다시 받기가 실패하면 화면을 고쳐 두고 안내한다`() {
        val repo = TestFriendRepository()
        val vm = FriendsViewModel(repo)
        repo.failLoad = true
        vm.onAccept(1)

        val state = vm.uiState.value
        assertTrue(state.requests.isEmpty())
        assertEquals(5, state.friends.size)
        assertEquals(0, state.friends.first { it.nickname == "지훈" }.appointmentCount)
        assertTrue(state.refreshFailed)
        assertFalse(state.actionFailed)
        assertTrue(state.pendingRequestIds.isEmpty())

        // 요청이 사라졌으니 같은 요청을 다시 수락할 수 없다
        vm.onAccept(1)
        assertEquals(1, repo.acceptCalls)
        assertEquals(5, vm.uiState.value.friends.size)
    }

    @Test
    fun `거절은 됐고 다시 받기가 실패하면 요청만 지우고 안내한다`() {
        val repo = TestFriendRepository()
        val vm = FriendsViewModel(repo)
        repo.failLoad = true
        vm.onDecline(1)

        assertTrue(vm.uiState.value.requests.isEmpty())
        assertEquals(4, vm.uiState.value.friends.size)
        assertTrue(vm.uiState.value.refreshFailed)
    }

    @Test
    fun `삭제는 됐고 다시 받기가 실패하면 친구를 지워 두고 안내한다`() {
        val repo = TestFriendRepository()
        val vm = FriendsViewModel(repo)
        val friend = vm.uiState.value.friends.first()
        repo.failLoad = true
        vm.onDeleteClick(friend)
        vm.onConfirm()

        assertEquals(3, vm.uiState.value.friends.size)
        assertTrue(vm.uiState.value.friends.none { it.userId == friend.userId })
        assertTrue(vm.uiState.value.refreshFailed)
        assertFalse(vm.uiState.value.actionFailed)
    }

    @Test
    fun `차단은 됐고 다시 받기가 실패하면 친구와 그 사람의 요청을 지운다`() {
        val repo = TestFriendRepository()
        val vm = FriendsViewModel(repo)
        val requester = vm.uiState.value.requests.first()
        val friend = vm.uiState.value.friends.first()
        repo.failLoad = true
        vm.onBlockClick(friend)
        vm.onConfirm()

        assertTrue(vm.uiState.value.friends.none { it.userId == friend.userId })
        assertTrue(vm.uiState.value.requests.none { it.userId == friend.userId })
        assertEquals(listOf(requester), vm.uiState.value.requests.filter { it.userId == requester.userId })
        assertTrue(vm.uiState.value.refreshFailed)
    }

    @Test
    fun `추가는 됐고 다시 받기가 실패하면 창을 닫고 안내한다`() {
        val repo = TestFriendRepository()
        val vm = FriendsViewModel(repo)
        repo.failLoad = true
        vm.add("SUAH3456")

        assertNull(vm.uiState.value.addDialog)
        assertTrue(vm.uiState.value.refreshFailed)
    }

    @Test
    fun `다시 불러오기를 누르면 목록을 받고 안내가 사라진다`() {
        val repo = TestFriendRepository()
        val vm = FriendsViewModel(repo)
        repo.failLoad = true
        vm.onAccept(1)
        vm.onRefreshFailedShown()
        assertFalse(vm.uiState.value.refreshFailed)

        // 또 실패하면 다시 안내한다
        vm.onRefreshRetry()
        assertTrue(vm.uiState.value.refreshFailed)

        repo.failLoad = false
        vm.onRefreshRetry()
        assertFalse(vm.uiState.value.refreshFailed)
        assertEquals(5, vm.uiState.value.friends.size)
        assertTrue(vm.uiState.value.requests.isEmpty())
    }

    @Test
    fun `변경이 실패하면 화면을 바꾸지 않고 실패만 알린다`() {
        val repo = TestFriendRepository()
        val vm = FriendsViewModel(repo)
        repo.failMutation = true
        vm.onAccept(1)

        assertEquals(1, vm.uiState.value.requests.size)
        assertEquals(4, vm.uiState.value.friends.size)
        assertTrue(vm.uiState.value.actionFailed)
        assertFalse(vm.uiState.value.refreshFailed)
    }
}
