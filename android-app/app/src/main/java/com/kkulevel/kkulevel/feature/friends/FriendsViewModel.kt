package com.kkulevel.kkulevel.feature.friends

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kkulevel.kkulevel.core.network.KkuApiException
import com.kkulevel.kkulevel.feature.friends.data.AddFriendRequest
import com.kkulevel.kkulevel.feature.friends.data.Friend
import com.kkulevel.kkulevel.feature.friends.data.FriendErrorCodes
import com.kkulevel.kkulevel.feature.friends.data.FriendRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

@HiltViewModel
class FriendsViewModel
    @Inject
    constructor(
        private val repository: FriendRepository,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(FriendsUiState())
        val uiState: StateFlow<FriendsUiState> = _uiState.asStateFlow()

        // 목록을 바꾸고 다시 받는 일을 한 번에 하나씩만 해요. 늦게 끝난 옛 응답이 새 상태를 덮지 않게요
        private val mutex = Mutex()
        private var addJob: Job? = null

        init {
            load()
        }

        fun load() {
            _uiState.update { it.copy(isLoading = true, loadFailed = false) }
            viewModelScope.launch {
                try {
                    val friends = repository.getFriends().items
                    val requests = repository.getRequests().items
                    val code = repository.getMyFriendCode().friendCode
                    _uiState.update {
                        it.copy(isLoading = false, friends = friends, requests = requests, myFriendCode = code)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _uiState.update { it.copy(isLoading = false, loadFailed = true) }
                }
            }
        }

        fun onQueryChange(query: String) {
            _uiState.update { it.copy(query = query) }
        }

        fun onAddClick() {
            _uiState.update { it.copy(addDialog = AddFriendDialogState()) }
        }

        fun onAddCodeChange(code: String) {
            _uiState.update { state ->
                state.copy(addDialog = state.addDialog?.copy(code = code, error = null))
            }
        }

        fun onAddDismiss() {
            addJob?.cancel()
            addJob = null
            _uiState.update { it.copy(addDialog = null) }
        }

        fun onAddSubmit() {
            val dialog = _uiState.value.addDialog ?: return
            val code = dialog.code.trim()
            if (code.isEmpty() || dialog.isSubmitting) return
            _uiState.update { it.copy(addDialog = dialog.copy(isSubmitting = true, error = null)) }
            addJob = viewModelScope.launch {
                try {
                    mutex.withLock {
                        val result = repository.addFriend(AddFriendRequest(code))
                        val notice = if (result.becameFriends) AddFriendNotice.BecameFriends else AddFriendNotice.Requested
                        // 요청은 갔으니 목록을 못 받아도 창은 닫아요. 상대가 수락해야 친구 목록에 보여요
                        val lists = runCatchingLists()
                        _uiState.update {
                            it.copy(
                                friends = lists?.first ?: it.friends,
                                requests = lists?.second ?: it.requests,
                                refreshFailed = it.refreshFailed || lists == null,
                                addDialog = null,
                                addNotice = notice,
                            )
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    val error = (e as? KkuApiException)?.toAddError() ?: AddFriendError.Network
                    _uiState.update { state ->
                        state.copy(addDialog = state.addDialog?.copy(isSubmitting = false, error = error))
                    }
                }
            }
        }

        fun onAccept(requestId: Long) =
            actOnRequest(requestId, local = { state ->
                val request = state.requests.firstOrNull { it.requestId == requestId }
                val friends =
                    if (request == null || state.friends.any { it.userId == request.userId }) {
                        state.friends
                    } else {
                        state.friends + Friend(request.userId, request.nickname, 0)
                    }
                state.copy(friends = friends, requests = state.requests.filterNot { it.requestId == requestId })
            }) { repository.acceptRequest(requestId) }

        fun onDecline(requestId: Long) =
            actOnRequest(requestId, local = { state ->
                state.copy(requests = state.requests.filterNot { it.requestId == requestId })
            }) { repository.declineRequest(requestId) }

        private fun actOnRequest(
            requestId: Long,
            local: (FriendsUiState) -> FriendsUiState,
            block: suspend () -> Unit,
        ) {
            // 이미 처리해서 목록에서 빠진 요청은 다시 보내지 않아요
            val state = _uiState.value
            if (requestId in state.pendingRequestIds || state.requests.none { it.requestId == requestId }) return
            _uiState.update { it.copy(pendingRequestIds = it.pendingRequestIds + requestId) }
            act(
                local = local,
                onDone = { _uiState.update { it.copy(pendingRequestIds = it.pendingRequestIds - requestId) } },
                block = block,
            )
        }

        private fun removeFriend(userId: Long): (FriendsUiState) -> FriendsUiState =
            { state ->
                state.copy(
                    friends = state.friends.filterNot { it.userId == userId },
                    requests = state.requests.filterNot { it.userId == userId },
                )
            }

        fun onDeleteClick(friend: Friend) {
            _uiState.update { it.copy(confirm = FriendConfirm.Delete(friend)) }
        }

        fun onBlockClick(friend: Friend) {
            _uiState.update { it.copy(confirm = FriendConfirm.Block(friend)) }
        }

        fun onConfirmDismiss() {
            _uiState.update { it.copy(confirm = null) }
        }

        fun onConfirm() {
            val confirm = _uiState.value.confirm ?: return
            _uiState.update { it.copy(confirm = null) }
            when (confirm) {
                is FriendConfirm.Delete ->
                    act(local = removeFriend(confirm.friend.userId)) { repository.deleteFriend(confirm.friend.userId) }
                is FriendConfirm.Block ->
                    act(local = removeFriend(confirm.friend.userId)) { repository.blockFriend(confirm.friend.userId) }
            }
        }

        fun onAddNoticeShown() {
            _uiState.update { it.copy(addNotice = null) }
        }

        fun onActionFailedShown() {
            _uiState.update { it.copy(actionFailed = false) }
        }

        fun onRefreshFailedShown() {
            _uiState.update { it.copy(refreshFailed = false) }
        }

        /** 목록만 다시 받아요. 또 실패하면 같은 안내를 다시 보여요 */
        fun onRefreshRetry() {
            viewModelScope.launch {
                mutex.withLock {
                    val lists = runCatchingLists()
                    _uiState.update {
                        it.copy(
                            friends = lists?.first ?: it.friends,
                            requests = lists?.second ?: it.requests,
                            refreshFailed = lists == null,
                        )
                    }
                }
            }
        }

        /**
         * 바꾸는 요청을 보내요. 성공하면 [local]로 화면을 먼저 고치고 목록을 다시 받아요.
         * 다시 받기가 실패하면 고친 화면을 두고 안내해요. 바꾸기가 실패하면 화면은 그대로예요
         */
        private fun act(
            local: (FriendsUiState) -> FriendsUiState,
            onDone: () -> Unit = {},
            block: suspend () -> Unit,
        ) {
            viewModelScope.launch {
                try {
                    mutex.withLock {
                        val failed =
                            try {
                                block()
                                false
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                true
                            }
                        if (!failed) _uiState.update(local)
                        val lists = runCatchingLists()
                        _uiState.update {
                            it.copy(
                                friends = lists?.first ?: it.friends,
                                requests = lists?.second ?: it.requests,
                                actionFailed = it.actionFailed || failed,
                                refreshFailed = it.refreshFailed || (!failed && lists == null),
                            )
                        }
                    }
                } finally {
                    onDone()
                }
            }
        }

        private suspend fun runCatchingLists() =
            try {
                repository.getFriends().items to repository.getRequests().items
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }

        private fun KkuApiException.toAddError(): AddFriendError =
            when (code) {
                FriendErrorCodes.FRIEND_CODE_NOT_FOUND -> AddFriendError.NotFound
                FriendErrorCodes.CANNOT_ADD_SELF -> AddFriendError.Self
                FriendErrorCodes.ALREADY_FRIEND -> AddFriendError.AlreadyFriend
                FriendErrorCodes.FRIEND_REQUEST_EXISTS -> AddFriendError.RequestExists
                else -> AddFriendError.Network
            }
    }
