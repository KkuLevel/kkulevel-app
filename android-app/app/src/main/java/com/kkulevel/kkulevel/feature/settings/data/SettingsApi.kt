package com.kkulevel.kkulevel.feature.settings.data

import com.kkulevel.kkulevel.data.model.MeResponse
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH

/** 서버 `NotificationSettingsController`와 `UserController`(`GET /users/me`)를 불러요 */
interface SettingsApi {
    @GET("users/me/notification-settings")
    suspend fun notificationSettings(): NotificationSettings

    @PATCH("users/me/notification-settings")
    suspend fun updateNotificationSettings(
        @Body patch: NotificationSettingsPatch,
    ): NotificationSettings

    /** 세션의 `AuthEndpoints.me`는 login_type을 버리는 `SessionUser`로 받아서, 전체 응답 모델로 따로 받아요 */
    @GET("users/me")
    suspend fun me(): MeResponse
}
