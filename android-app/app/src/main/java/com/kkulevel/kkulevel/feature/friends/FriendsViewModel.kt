package com.kkulevel.kkulevel.feature.friends

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kkulevel.kkulevel.feature.friends.data.AddFriendRequest
import com.kkulevel.kkulevel.feature.friends.data.Friend
import com.kkulevel.kkulevel.feature.friends.data.FriendApiException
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
                        repository.addFriend(AddFriendRequest(code))
                        // 추가는 됐으니 목록을 못 받아도 창은 닫아요
                        val lists = runCatchingLists()
                        _uiState.update {
                            it.copy(
                                friends = lists?.first ?: it.friends,
                                requests = lists?.second ?: it.requests,
                                addDialog = null,
                            )
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    val error = (e as? FriendApiException)?.toAddError() ?: AddFriendError.Network
                    _uiState.update { state ->
                        state.copy(addDialog = state.addDialog?.copy(isSubmitting = false, error = error))
                    }
                }
            }
        }

        fun onAccept(requestId: Long) = actOnRequest(requestId) { repository.acceptRequest(requestId) }

        fun onDecline(requestId: Long) = actOnRequest(requestId) { repository.declineRequest(requestId) }

        private fun actOnRequest(
            requestId: Long,
            block: suspend () -> Unit,
        ) {
            if (requestId in _uiState.value.pendingRequestIds) return
            _uiState.update { it.copy(pendingRequestIds = it.pendingRequestIds + requestId) }
            act(onDone = { _uiState.update { it.copy(pendingRequestIds = it.pendingRequestIds - requestId) } }, block)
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
                is FriendConfirm.Delete -> act { repository.deleteFriend(confirm.friend.userId) }
                is FriendConfirm.Block -> act { repository.blockFriend(confirm.friend.userId) }
            }
        }

        fun onActionFailedShown() {
            _uiState.update { it.copy(actionFailed = false) }
        }

        /** 바꾸는 요청을 보내고 목록을 다시 받아요. 바꾸기가 실패해도 서버 기준으로 맞춰요 */
        private fun act(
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
                        val lists = runCatchingLists()
                        _uiState.update {
                            it.copy(
                                friends = lists?.first ?: it.friends,
                                requests = lists?.second ?: it.requests,
                                // 바꾸기는 됐고 다시 받기만 실패한 경우는 실패로 알리지 않아요
                                actionFailed = it.actionFailed || failed,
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

        private fun FriendApiException.toAddError(): AddFriendError =
            when (code) {
                FriendApiException.FRIEND_CODE_NOT_FOUND -> AddFriendError.NotFound
                FriendApiException.CANNOT_ADD_SELF -> AddFriendError.Self
                FriendApiException.ALREADY_FRIEND -> AddFriendError.AlreadyFriend
                else -> AddFriendError.Network
            }
    }
