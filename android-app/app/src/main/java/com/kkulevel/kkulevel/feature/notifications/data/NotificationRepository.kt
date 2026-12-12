package com.kkulevel.kkulevel.feature.notifications.data

import kotlinx.coroutines.flow.StateFlow

/** 알림 목록 API (11). 서버에 아직 없는 초안이에요 */
interface NotificationRepository {
    /** 최신순 알림. 아직 불러오지 않았으면 null이에요 */
    val items: StateFlow<List<NotificationItem>?>

    /** `GET /notifications`. 불러온 결과를 [items]에 반영해요 */
    suspend fun refresh()

    /** `POST /notifications/{id}/read` */
    suspend fun markRead(id: Long)

    /** `POST /notifications/read-all` */
    suspend fun markAllRead()
}
