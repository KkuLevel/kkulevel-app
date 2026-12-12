package com.kkulevel.kkulevel.feature.notifications.data

import kotlinx.coroutines.flow.StateFlow

/** 알림 목록 API (11). 서버 구현은 [ServerNotificationRepository]예요 */
interface NotificationRepository {
    /** 로그아웃하거나 다른 계정으로 바꿀 때 불러온 목록을 비워요 */
    suspend fun clearAccountState()

    /** 최신순 알림. 아직 불러오지 않았으면 null이에요 */
    val items: StateFlow<List<NotificationItem>?>

    /** `GET /notifications`. 불러온 결과를 [items]에 반영해요 */
    suspend fun refresh()

    /** `POST /notifications/{id}/read` */
    suspend fun markRead(id: Long)

    /** `POST /notifications/read-all` */
    suspend fun markAllRead()
}
