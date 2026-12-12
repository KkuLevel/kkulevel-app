package com.kkulevel.kkulevel.feature.settings.data

import com.kkulevel.kkulevel.core.network.kkuApiCall
import com.kkulevel.kkulevel.data.model.MeResponse

/** 서버 설정 API예요. 들고 있는 상태가 없어서 부를 때마다 서버에 물어요 */
class ServerSettingsRepository(
    private val api: SettingsApi,
) : SettingsRepository {
    override suspend fun getNotificationSettings(): NotificationSettings = kkuApiCall { api.notificationSettings() }

    override suspend fun updateNotificationSettings(patch: NotificationSettingsPatch): NotificationSettings =
        kkuApiCall { api.updateNotificationSettings(patch) }

    override suspend fun getMe(): MeResponse = kkuApiCall { api.me() }

    override suspend fun changeEmail(
        email: String,
        currentPassword: String,
    ): MeResponse = kkuApiCall { api.changeEmail(ChangeEmailRequest(email, currentPassword)) }

    override suspend fun changePassword(
        currentPassword: String,
        newPassword: String,
    ) = kkuApiCall { api.changePassword(ChangePasswordRequest(currentPassword, newPassword)) }
}
