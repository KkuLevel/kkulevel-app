package com.kkulevel.kkulevel.feature.settings.data

import com.kkulevel.kkulevel.data.model.LoginType

interface SettingsRepository {
    /** `GET /users/me/notification-settings` */
    suspend fun getNotificationSettings(): NotificationSettings

    /** `PATCH /users/me/notification-settings`. 바뀐 키만 보내고, 바뀐 뒤의 전체 값을 돌려받아요 */
    suspend fun updateNotificationSettings(patch: NotificationSettingsPatch): NotificationSettings

    /** 로그인 방식. `GET /users/me`의 login_type에서 읽는다고 가정해요 */
    suspend fun getLoginType(): LoginType
}
