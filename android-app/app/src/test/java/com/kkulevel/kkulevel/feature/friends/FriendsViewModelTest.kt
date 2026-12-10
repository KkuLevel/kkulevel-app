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
        assertEquals("KKU0001", state.myFriendCode)
    }

    @Test
    fun `아는 코드로 추가하면 친구 목록에 들어가고 창이 닫힌다`() {
        val vm = viewModel()
        vm.add("kku2048")

        assertTrue(vm.uiState.value.friends.any { it.nickname == "연우" })
        assertNull(vm.uiState.value.addDialog)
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
        vm.add("KKU0001")
        assertEquals(AddFriendError.Self, vm.uiState.value.addDialog?.error)

        vm.onAddCodeChange("KKU1002")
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

        vm.add("KKU1002")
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
        vm.add("KKU2048")

        val dialog = vm.uiState.value.addDialog
        assertEquals(AddFriendError.Network, dialog?.error)
        assertFalse(dialog!!.isSubmitting)
    }

    @Test
    fun `추가 중에 다시 누르면 요청을 한 번만 보낸다`() {
        val repo = TestFriendRepository().apply { gate = CompletableDeferred() }
        val vm = FriendsViewModel(repo)
        vm.add("KKU2048")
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
        vm.add("KKU2048")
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
}
