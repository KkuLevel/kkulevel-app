package com.kkulevel.kkulevel.feature.settings.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 서버가 실제로 보내는 푸시 종류예요 (server NotificationType의 submitted, result, feedback_request).
 * 설정 화면은 이 순서대로 토글을 그려요. 서버가 새 종류를 지원하면 여기에 한 줄을 더하고,
 * [NotificationSettings]·[NotificationSettingsPatch]의 필드와 화면 문구를 맞춰요
 */
enum class NotificationKey {
    SUBMITTED,
    RESULT,
    FEEDBACK_REQUEST,
}

/** `GET`·`PATCH /users/me/notification-settings`의 응답. 서버는 세 값을 항상 모두 보내요 */
@Serializable
data class NotificationSettings(
    @SerialName("submitted") val submitted: Boolean = true,
    @SerialName("result") val result: Boolean = true,
    @SerialName("feedback_request") val feedbackRequest: Boolean = true,
) {
    operator fun get(key: NotificationKey): Boolean =
        when (key) {
            NotificationKey.SUBMITTED -> submitted
            NotificationKey.RESULT -> result
            NotificationKey.FEEDBACK_REQUEST -> feedbackRequest
        }

    fun with(
        key: NotificationKey,
        enabled: Boolean,
    ): NotificationSettings =
        when (key) {
            NotificationKey.SUBMITTED -> copy(submitted = enabled)
            NotificationKey.RESULT -> copy(result = enabled)
            NotificationKey.FEEDBACK_REQUEST -> copy(feedbackRequest = enabled)
        }
}

/** `PATCH /users/me/notification-settings`. 보낸 키만 바뀌어요 (null인 필드는 JSON에서 빠져요) */
@Serializable
data class NotificationSettingsPatch(
    @SerialName("submitted") val submitted: Boolean? = null,
    @SerialName("result") val result: Boolean? = null,
    @SerialName("feedback_request") val feedbackRequest: Boolean? = null,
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
            }
    }
}
