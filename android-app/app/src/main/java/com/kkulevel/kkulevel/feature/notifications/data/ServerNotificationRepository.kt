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
 * 요청은 하나씩 차례로 해요. 계정이 바뀌면 세대 번호를 올리고, 이전 세대에서 시작한 응답은 [items]에 넣지 않아요.
 * 비우기는 잠금을 기다리지 않아서 멈춘 요청이 있어도 로그아웃이 바로 끝나요.
 */
class ServerNotificationRepository(
    private val api: NotificationApi,
    private val clock: Clock = Clock.systemDefaultZone(),
) : NotificationRepository {
    private val state = MutableStateFlow<List<NotificationItem>?>(null)
    override val items: StateFlow<List<NotificationItem>?> = state.asStateFlow()
    private val stateLock = Any()

    /** 계정마다 따로 갖는 잠금이에요. 비우면 새 것으로 바뀌어서 새 계정은 멈춘 이전 요청을 기다리지 않아요 */
    private class Generation {
        val mutex = Mutex()
    }

    @Volatile
    private var generation = Generation()

    override suspend fun clearAccountState() {
        synchronized(stateLock) {
            generation = Generation()
            state.value = null
        }
    }

    /** 시작할 때 본 세대 그대로일 때만 상태를 바꿔요 */
    private fun applyIfCurrent(
        startedGeneration: Generation,
        block: () -> Unit,
    ) {
        synchronized(stateLock) {
            if (generation === startedGeneration) block()
        }
    }

    override suspend fun refresh() {
        val started = generation
        started.mutex.withLock {
            val items = kkuApiCall { api.list() }.items
            applyIfCurrent(started) { state.value = items }
        }
    }

    override suspend fun markRead(id: Long) {
        val started = generation
        started.mutex.withLock {
            kkuApiCall { api.markRead(id) }
            val now = OffsetDateTime.now(clock)
            applyIfCurrent(started) {
                state.update { list -> list?.map { if (it.id == id && it.isUnread) it.copy(readAt = now) else it } }
            }
        }
    }

    override suspend fun markAllRead() {
        val started = generation
        started.mutex.withLock {
            kkuApiCall { api.markAllRead() }
            val now = OffsetDateTime.now(clock)
            applyIfCurrent(started) {
                state.update { list -> list?.map { if (it.isUnread) it.copy(readAt = now) else it } }
            }
        }
    }
}
