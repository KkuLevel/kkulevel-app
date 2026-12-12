package com.kkulevel.kkulevel.feature.settings.data

import com.kkulevel.kkulevel.core.network.KkuApiException
import com.kkulevel.kkulevel.data.model.LoginType
import com.kkulevel.kkulevel.data.model.MeResponse
import kotlinx.coroutines.delay

/**
 * 메모리에만 저장하는 가짜예요. [shouldFail]을 켜면 요청이 실패해요 (테스트와 실패 화면 확인용).
 * 이메일·비밀번호 변경은 서버처럼 지금 비밀번호([password])를 확인하고, [takenEmails]면 중복으로 거절해요.
 */
class FakeSettingsRepository(
    initial: NotificationSettings = NotificationSettings(),
    // 와이어프레임에 계정 구역이 보여서 데모 사용자는 이메일 계정이에요 (공유 가짜 사용자는 카카오라 숨겨질 거예요)
    private val loginType: LoginType = LoginType.EMAIL,
    email: String = DEMO_EMAIL,
    password: String = DEMO_PASSWORD,
    private val takenEmails: Set<String> = setOf(TAKEN_EMAIL),
    private val latencyMillis: Long = 0L,
) : SettingsRepository {
    @Volatile
    var shouldFail: Boolean = false

    @Volatile
    private var settings: NotificationSettings = initial

    @Volatile
    var email: String? = email.takeIf { loginType == LoginType.EMAIL }
        private set

    @Volatile
    var password: String = password
        private set

    override suspend fun getNotificationSettings(): NotificationSettings {
        simulate()
        return settings
    }

    override suspend fun updateNotificationSettings(patch: NotificationSettingsPatch): NotificationSettings {
        simulate()
        settings =
            settings.copy(
                submitted = patch.submitted ?: settings.submitted,
                result = patch.result ?: settings.result,
                feedbackRequest = patch.feedbackRequest ?: settings.feedbackRequest,
                friendRequest = patch.friendRequest ?: settings.friendRequest,
            )
        return settings
    }

    override suspend fun getMe(): MeResponse {
        simulate()
        return me()
    }

    override suspend fun changeEmail(
        email: String,
        currentPassword: String,
    ): MeResponse {
        simulate()
        checkAccount(currentPassword)
        if (takenEmails.any { it.equals(email, ignoreCase = true) }) {
            throw KkuApiException(AccountErrorCode.EMAIL_TAKEN, 409)
        }
        this.email = email
        return me()
    }

    override suspend fun changePassword(
        currentPassword: String,
        newPassword: String,
    ) {
        simulate()
        checkAccount(currentPassword)
        password = newPassword
    }

    private fun checkAccount(currentPassword: String) {
        if (loginType != LoginType.EMAIL) throw KkuApiException(AccountErrorCode.NOT_EMAIL_ACCOUNT, 403)
        if (currentPassword != password) throw KkuApiException(AccountErrorCode.WRONG_PASSWORD, 400)
    }

    private fun me() =
        MeResponse(
            id = 1,
            nickname = "민지",
            loginType = loginType,
            email = email,
            onboarded = true,
            termsAgreed = true,
        )

    private suspend fun simulate() {
        if (latencyMillis > 0) delay(latencyMillis)
        if (shouldFail) throw RuntimeException("fake settings failure")
    }

    companion object {
        const val DEMO_EMAIL = "minji@example.com"

        /** debug 가짜 데이터에서 12-A·12-B의 지금 비밀번호예요. 다른 값을 넣으면 "비밀번호가 맞지 않아요"가 나와요 */
        const val DEMO_PASSWORD = "password1"

        /** 이 주소로 바꾸면 "이미 가입된 이메일이에요"가 나와요 */
        const val TAKEN_EMAIL = "taken@example.com"
    }
}
