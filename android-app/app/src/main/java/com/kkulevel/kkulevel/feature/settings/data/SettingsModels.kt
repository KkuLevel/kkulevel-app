package com.kkulevel.kkulevel.feature.settings.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 서버가 보내는 푸시 종류예요 (server NotificationType의 submitted, result, feedback_request, friend_request).
 * 설정 화면은 이 순서대로 토글을 그려요. 서버가 새 종류를 지원하면 여기에 한 줄을 더하고,
 * [NotificationSettings]·[NotificationSettingsPatch]의 필드와 화면 문구를 맞춰요
 */
enum class NotificationKey {
    SUBMITTED,
    RESULT,
    FEEDBACK_REQUEST,
    FRIEND_REQUEST,
}

/** `GET`·`PATCH /users/me/notification-settings`의 응답. 서버는 [NotificationKey]마다 값을 항상 모두 보내요 */
@Serializable
data class NotificationSettings(
    @SerialName("submitted") val submitted: Boolean = true,
    @SerialName("result") val result: Boolean = true,
    @SerialName("feedback_request") val feedbackRequest: Boolean = true,
    @SerialName("friend_request") val friendRequest: Boolean = true,
) {
    operator fun get(key: NotificationKey): Boolean =
        when (key) {
            NotificationKey.SUBMITTED -> submitted
            NotificationKey.RESULT -> result
            NotificationKey.FEEDBACK_REQUEST -> feedbackRequest
            NotificationKey.FRIEND_REQUEST -> friendRequest
        }

    fun with(
        key: NotificationKey,
        enabled: Boolean,
    ): NotificationSettings =
        when (key) {
            NotificationKey.SUBMITTED -> copy(submitted = enabled)
            NotificationKey.RESULT -> copy(result = enabled)
            NotificationKey.FEEDBACK_REQUEST -> copy(feedbackRequest = enabled)
            NotificationKey.FRIEND_REQUEST -> copy(friendRequest = enabled)
        }
}

/** `PATCH /users/me/notification-settings`. 보낸 키만 바뀌어요 (null인 필드는 JSON에서 빠져요) */
@Serializable
data class NotificationSettingsPatch(
    @SerialName("submitted") val submitted: Boolean? = null,
    @SerialName("result") val result: Boolean? = null,
    @SerialName("feedback_request") val feedbackRequest: Boolean? = null,
    @SerialName("friend_request") val friendRequest: Boolean? = null,
) {
    companion object {
        fun of(
            key: NotificationKey,
            enabled: Boolean,
        ): NotificationSettingsPatch =
            when (key) {
                NotificationKey.SUBMITTED -> NotificationSettingsPatch(submitted = enabled)
                NotificationKey.RESULT -> NotificationSettingsPatch(result = enabled)
                NotificationKey.FEEDBACK_REQUEST -> NotificationSettingsPatch(feedbackRequest = enabled)
                NotificationKey.FRIEND_REQUEST -> NotificationSettingsPatch(friendRequest = enabled)
            }
    }
}

/** `PUT /users/me/email` */
@Serializable
data class ChangeEmailRequest(
    @SerialName("email") val email: String,
    @SerialName("current_password") val currentPassword: String,
)

/** `PUT /users/me/password`. 성공하면 204이고, 이 기기 세션은 남고 다른 기기는 로그아웃돼요 */
@Serializable
data class ChangePasswordRequest(
    @SerialName("current_password") val currentPassword: String,
    @SerialName("new_password") val newPassword: String,
)

/** 이메일·비밀번호 변경에서 서버가 보내는 에러 코드예요 */
object AccountErrorCode {
    const val WRONG_PASSWORD = "AUTH_WRONG_PASSWORD"
    const val EMAIL_TAKEN = "AUTH_EMAIL_TAKEN"
    const val NOT_EMAIL_ACCOUNT = "AUTH_NOT_EMAIL_ACCOUNT"
    const val INVALID_REQUEST = "INVALID_REQUEST"
}
