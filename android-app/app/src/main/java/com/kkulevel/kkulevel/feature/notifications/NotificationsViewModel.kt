package com.kkulevel.kkulevel.feature.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kkulevel.kkulevel.feature.notifications.data.NotificationItem
import com.kkulevel.kkulevel.feature.notifications.data.NotificationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class NotificationsViewModel
    @Inject
    constructor(
        private val repository: NotificationRepository,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(NotificationsUiState())
        val uiState: StateFlow<NotificationsUiState> = _uiState.asStateFlow()

        private val _openEvents = Channel<NotificationTarget>(Channel.BUFFERED)

        /** 읽음 처리를 마친 뒤 이동할 화면. Route가 받아 onOpen으로 넘겨요 */
        val openEvents: Flow<NotificationTarget> = _openEvents.receiveAsFlow()

        private val _markAllReadFailed = Channel<Unit>(Channel.BUFFERED)

        /** 모두 읽음이 실패했을 때 한 번씩 흘러요. Route가 스낵바로 알려요 */
        val markAllReadFailed: Flow<Unit> = _markAllReadFailed.receiveAsFlow()

        /** 이동을 이미 내보낸 알림. 더블 탭으로 같은 화면이 두 번 쌓이지 않게 해요 */
        private val opening = mutableSetOf<Long>()
        private var loadJob: Job? = null

        init {
            viewModelScope.launch {
                repository.items.filterNotNull().collect { list ->
                    _uiState.update { it.copy(items = list) }
                }
            }
        }

        /** 화면이 보일 때마다(처음, 푸시를 보고 돌아왔을 때) 불러와요. 이미 불러오는 중이면 건너뛰어요 */
        fun load() {
            if (loadJob?.isActive == true) return
            loadJob = viewModelScope.launch {
                _uiState.update { it.copy(isLoading = true, hasError = false) }
                try {
                    repository.refresh()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _uiState.update { it.copy(hasError = true) }
                } finally {
                    _uiState.update { it.copy(isLoading = false) }
                }
            }
        }

        fun onItemClick(item: NotificationItem) {
            // 모르는 type이면 아무 일도 하지 않아요 (읽음 처리도 안 해요)
            val target = item.target ?: return
            if (!opening.add(item.id)) return
            // 이동이 먼저예요. 읽음 처리는 뒤에서 하고, 실패해도 돌아오면 안 읽음으로 남을 뿐이에요
            _openEvents.trySend(target)
            viewModelScope.launch {
                try {
                    if (item.isUnread) repository.markRead(item.id)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // 위 설명 참고
                } finally {
                    opening.remove(item.id)
                }
            }
        }

        fun onMarkAllRead() {
            viewModelScope.launch {
                try {
                    repository.markAllRead()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _markAllReadFailed.trySend(Unit)
                }
            }
        }
    }
