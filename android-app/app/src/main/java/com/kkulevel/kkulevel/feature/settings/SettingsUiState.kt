package com.kkulevel.kkulevel.feature.settings

import com.kkulevel.kkulevel.feature.settings.data.NotificationKey
import com.kkulevel.kkulevel.feature.settings.data.NotificationSettings

enum class SettingsMessage {
    TOGGLE_FAILED,
}

data class SettingsUiState(
    val isLoading: Boolean = true,
    val loadFailed: Boolean = false,
    val notifications: NotificationSettings = NotificationSettings(),
    /** 요청이 끝나지 않은 토글. 이 키의 탭은 무시해요 */
    val pendingKeys: Set<NotificationKey> = emptySet(),
    /** 이메일 로그인 계정만 이메일·비밀번호를 바꿀 수 있다고 가정해요. 소셜 로그인이면 계정 구역을 숨겨요 */
    val showAccountSection: Boolean = false,
    val message: SettingsMessage? = null,
)
