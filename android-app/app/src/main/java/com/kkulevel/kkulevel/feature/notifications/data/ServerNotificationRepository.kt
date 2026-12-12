package com.kkulevel.kkulevel.feature.notifications.data

import com.kkulevel.kkulevel.core.network.kkuApiCall
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import java.time.OffsetDateTime

/**
 * 서버 알림 API예요. 읽음 처리가 성공하면 목록을 다시 받지 않고 [items]에서 바로 고쳐요.
 * 요청은 하나씩 차례로 해요. 로그아웃 뒤에 늦게 온 이전 계정의 응답이 [items]에 남지 않게 하려는 거예요.
 */
class ServerNotificationRepository(
    private val api: NotificationApi,
    private val clock: Clock = Clock.systemDefaultZone(),
) : NotificationRepository {
    private val state = MutableStateFlow<List<NotificationItem>?>(null)
    override val items: StateFlow<List<NotificationItem>?> = state.asStateFlow()
    private val mutex = Mutex()

    override suspend fun clearAccountState() {
        mutex.withLock { state.value = null }
    }

    override suspend fun refresh() {
        mutex.withLock { state.value = kkuApiCall { api.list() }.items }
    }

    override suspend fun markRead(id: Long) {
        mutex.withLock {
            kkuApiCall { api.markRead(id) }
            val now = OffsetDateTime.now(clock)
            state.update { list -> list?.map { if (it.id == id && it.isUnread) it.copy(readAt = now) else it } }
        }
    }

    override suspend fun markAllRead() {
        mutex.withLock {
            kkuApiCall { api.markAllRead() }
            val now = OffsetDateTime.now(clock)
            state.update { list -> list?.map { if (it.isUnread) it.copy(readAt = now) else it } }
        }
    }
}
