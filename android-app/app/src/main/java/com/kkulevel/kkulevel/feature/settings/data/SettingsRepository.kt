package com.kkulevel.kkulevel.feature.settings.data

import com.kkulevel.kkulevel.data.model.MeResponse

interface SettingsRepository {
    /** `GET /users/me/notification-settings` */
    suspend fun getNotificationSettings(): NotificationSettings

    /** `PATCH /users/me/notification-settings`. 바뀐 키만 보내고, 바뀐 뒤의 전체 값을 돌려받아요 */
    suspend fun updateNotificationSettings(patch: NotificationSettingsPatch): NotificationSettings

    /** `GET /users/me`. 계정 구역은 login_type, 12-A는 email을 써요 */
    suspend fun getMe(): MeResponse

    /** `PUT /users/me/email`. 실패 코드는 [AccountErrorCode]예요 */
    suspend fun changeEmail(
        email: String,
        currentPassword: String,
    ): MeResponse

    /** `PUT /users/me/password`. 실패 코드는 [AccountErrorCode]예요 */
    suspend fun changePassword(
        currentPassword: String,
        newPassword: String,
    )
}
