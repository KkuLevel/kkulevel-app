package com.kkulevel.kkulevel.feature.notifications

import com.kkulevel.kkulevel.feature.notifications.data.NotificationItem

/** 화면이 그릴 값이에요. 목록이 비면 처음 불러오는 중인지, 실패했는지, 정말 비었는지를 나머지 값으로 가려요 */
data class NotificationsUiState(
    val items: List<NotificationItem> = emptyList(),
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
) {
    val hasUnread: Boolean get() = items.any { it.isUnread }
}
