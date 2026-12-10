package com.kkulevel.kkulevel.feature.settings.data

import com.kkulevel.kkulevel.data.model.LoginType
import kotlinx.coroutines.delay

/** 메모리에만 저장하는 가짜예요. [shouldFail]을 켜면 요청이 실패해요 (테스트와 실패 화면 확인용) */
class FakeSettingsRepository(
    initial: NotificationSettings = NotificationSettings(),
    // 와이어프레임에 계정 구역이 보여서 데모 사용자는 이메일 계정이에요 (공유 가짜 사용자는 카카오라 숨겨질 거예요)
    private val loginType: LoginType = LoginType.EMAIL,
    private val latencyMillis: Long = 0L,
) : SettingsRepository {
    @Volatile
    var shouldFail: Boolean = false

    @Volatile
    private var settings: NotificationSettings = initial

    override suspend fun getNotificationSettings(): NotificationSettings {
        simulate()
        return settings
    }

    override suspend fun updateNotificationSettings(patch: NotificationSettingsPatch): NotificationSettings {
        simulate()
        settings =
            settings.copy(
                appointmentInvite = patch.appointmentInvite ?: settings.appointmentInvite,
                result = patch.result ?: settings.result,
                feedbackRequest = patch.feedbackRequest ?: settings.feedbackRequest,
                marketing = patch.marketing ?: settings.marketing,
            )
        return settings
    }

    override suspend fun getLoginType(): LoginType {
        simulate()
        return loginType
    }

    private suspend fun simulate() {
        if (latencyMillis > 0) delay(latencyMillis)
        if (shouldFail) throw RuntimeException("fake settings failure")
    }
}
