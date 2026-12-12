package com.kkulevel.kkulevel.feature.friends

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kkulevel.kkulevel.core.network.KkuApiException
import com.kkulevel.kkulevel.feature.friends.data.BlockedUser
import com.kkulevel.kkulevel.feature.friends.data.FriendErrorCodes
import com.kkulevel.kkulevel.feature.friends.data.FriendRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

@HiltViewModel
class FriendBlocksViewModel
    @Inject
    constructor(
        private val repository: FriendRepository,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(FriendBlocksUiState())
        val uiState: StateFlow<FriendBlocksUiState> = _uiState.asStateFlow()

        // 해제와 다시 받기를 한 번에 하나씩 해요. 늦게 온 옛 목록이 지운 행을 되살리지 않게요
        private val mutex = Mutex()

        init {
            load()
        }

        fun load() {
            _uiState.update { it.copy(isLoading = true, loadFailed = false) }
            viewModelScope.launch {
                try {
                    val blocked = mutex.withLock { repository.getBlockedUsers() }
                    _uiState.update { it.copy(isLoading = false, blocked = blocked) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _uiState.update { it.copy(isLoading = false, loadFailed = true) }
                }
            }
        }

        /** 다시 보일 때 목록만 새로 받아요. 처음 불러오는 중이거나 실패 화면이면 건너뛰어요. 다시 받기가 실패하면 보던 목록을 둬요 */
        fun onStart() {
            val state = _uiState.value
            if (state.isLoading || state.loadFailed) return
            viewModelScope.launch {
                mutex.withLock {
                    val fresh = runCatchingBlocked() ?: return@withLock
                    _uiState.update { it.copy(blocked = fresh) }
                }
            }
        }

        /** 확인 없이 바로 풀어요. 실패하면 알리고 목록을 새로 받아요. 이미 풀린 사람이면 새 목록에서 빠져요 */
        fun onUnblock(userId: Long) {
            val state = _uiState.value
            if (userId in state.pendingUserIds || state.blocked.none { it.userId == userId }) return
            _uiState.update { it.copy(pendingUserIds = it.pendingUserIds + userId) }
            viewModelScope.launch {
                try {
                    mutex.withLock {
                        val error =
                            try {
                                repository.unblock(userId)
                                null
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                val code = (e as? KkuApiException)?.code
                                if (code == FriendErrorCodes.FRIEND_NOT_FOUND) UnblockError.AlreadyUnblocked else UnblockError.Failed
                            }
                        if (error != null) {
                            val fresh = runCatchingBlocked()
                            _uiState.update { it.copy(blocked = fresh ?: it.blocked, actionError = error) }
                        } else {
                            _uiState.update { s -> s.copy(blocked = s.blocked.filterNot { it.userId == userId }) }
                        }
                    }
                } finally {
                    _uiState.update { it.copy(pendingUserIds = it.pendingUserIds - userId) }
                }
            }
        }

        fun onActionErrorShown() {
            _uiState.update { it.copy(actionError = null) }
        }

        private suspend fun runCatchingBlocked(): List<BlockedUser>? =
            try {
                repository.getBlockedUsers()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
    }
