package com.kkulevel.kkulevel.feature.notifications.data

import com.kkulevel.kkulevel.core.network.ApiItems
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

/** 서버 `NotificationController`와 경로·메서드가 같아요 */
interface NotificationApi {
    /** 최신순, 최근 100개까지 */
    @GET("notifications")
    suspend fun list(): ApiItems<NotificationItem>

    /** 204. 남의 알림이거나 없으면 404 `NOTIFICATION_NOT_FOUND` */
    @POST("notifications/{id}/read")
    suspend fun markRead(
        @Path("id") id: Long,
    )

    /** 204 */
    @POST("notifications/read-all")
    suspend fun markAllRead()
}
