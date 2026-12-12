package com.kkulevel.kkulevel.feature.notifications.data

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.Clock
import java.time.LocalTime
import java.time.OffsetDateTime

/** 서버 없이 메모리에만 두는 가짜예요. 기본 데이터는 Figma의 5줄(안 읽음 2)이에요 */
class FakeNotificationRepository(
    private val clock: Clock = Clock.systemDefaultZone(),
    private val latencyMillis: Long = 0L,
    private val initial: List<NotificationItem>? = null,
) : NotificationRepository {
    private val _items = MutableStateFlow<List<NotificationItem>?>(null)
    override val items: StateFlow<List<NotificationItem>?> = _items.asStateFlow()

    private var stored: List<NotificationItem> = initial ?: sample()

    private val stateLock = Any()
    private var generation = 0L

    private fun currentGeneration() = synchronized(stateLock) { generation }

    /** 시작할 때 본 세대 그대로일 때만 쓰기를 해요 */
    private fun applyIfCurrent(
        started: Long,
        block: () -> Unit,
    ) {
        synchronized(stateLock) {
            if (generation == started) block()
        }
    }

    /** 읽음 처리한 것도 처음 데이터로 되돌려요 */
    override suspend fun clearAccountState() {
        synchronized(stateLock) {
            generation++
            stored = initial ?: sample()
            _items.value = null
        }
    }

    // 대기 중에 계정이 바뀌었으면 이전 계정의 결과는 넣지 않아요
    override suspend fun refresh() {
        val started = currentGeneration()
        delay(latencyMillis)
        applyIfCurrent(started) { _items.value = stored }
    }

    override suspend fun markRead(id: Long) {
        val started = currentGeneration()
        delay(latencyMillis)
        val now = OffsetDateTime.now(clock)
        applyIfCurrent(started) {
            stored = stored.map { if (it.id == id && it.isUnread) it.copy(readAt = now) else it }
            _items.update { stored }
        }
    }

    override suspend fun markAllRead() {
        val started = currentGeneration()
        delay(latencyMillis)
        val now = OffsetDateTime.now(clock)
        applyIfCurrent(started) {
            stored = stored.map { if (it.isUnread) it.copy(readAt = now) else it }
            _items.update { stored }
        }
    }

    private fun sample(): List<NotificationItem> {
        val now = OffsetDateTime.now(clock)
        // "어제"와 "2일 전"은 달력 날짜 기준(전날, 이틀 전)이라 몇 시에 보든 맞도록 날짜에서 만들어요
        val yesterday = now.minusDays(1).with(LocalTime.of(20, 0))
        val twoDaysAgo = now.minusDays(2).with(LocalTime.of(18, 0))
        return listOf(
            NotificationItem(
                id = 5, type = "friend_request", title = "친구 요청", body = "지훈님이 친구 요청을 보냈어요",
                createdAt = twoDaysAgo,
                readAt = twoDaysAgo,
            ),
            NotificationItem(
                id = 4, type = "feedback_request", appointmentId = 4, title = "어제 약속은 어땠어요?",
                body = "어제 '을지로 저녁' 어땠어요? 피드백을 남겨 주세요",
                createdAt = yesterday,
                readAt = yesterday,
            ),
            NotificationItem(
                id = 3, type = "submitted", appointmentId = 3, title = "레벨 입력 2/3",
                body = "서연님이 레벨을 입력했어요 (2/3)",
                createdAt = now.minusHours(3),
                readAt = now.minusHours(2),
            ),
            NotificationItem(
                id = 2, type = "result", appointmentId = 2, title = "결과가 나왔어요",
                body = "결과가 나왔어요: 오늘은 너 기준 4",
                createdAt = now.minusHours(1),
            ),
            NotificationItem(
                id = 1, type = "submitted", appointmentId = 7, title = "레벨 입력 1/3",
                body = "민지님이 '토요일 성수 브런치'에 초대했어요",
                createdAt = now.minusMinutes(5),
            ),
        ).sortedByDescending { it.createdAt }
    }
}
