package com.kkulevel.kkulevel.feature.settings.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** 푸시 종류. 서버의 NotificationType과 1:1이 아니에요. 어긋나는 점은 PR 본문에 적어요 */
enum class NotificationKey {
    APPOINTMENT_INVITE,
    RESULT,
    FEEDBACK_REQUEST,
    MARKETING,
}

/** `GET`·`PATCH /users/me/notification-settings`의 응답 (가정한 API 초안) */
@Serializable
data class NotificationSettings(
    @SerialName("appointment_invite") val appointmentInvite: Boolean = true,
    @SerialName("result") val result: Boolean = true,
    @SerialName("feedback_request") val feedbackRequest: Boolean = true,
    @SerialName("marketing") val marketing: Boolean = false,
) {
    operator fun get(key: NotificationKey): Boolean =
        when (key) {
            NotificationKey.APPOINTMENT_INVITE -> appointmentInvite
            NotificationKey.RESULT -> result
            NotificationKey.FEEDBACK_REQUEST -> feedbackRequest
            NotificationKey.MARKETING -> marketing
        }

    fun with(
        key: NotificationKey,
        enabled: Boolean,
    ): NotificationSettings =
        when (key) {
            NotificationKey.APPOINTMENT_INVITE -> copy(appointmentInvite = enabled)
            NotificationKey.RESULT -> copy(result = enabled)
            NotificationKey.FEEDBACK_REQUEST -> copy(feedbackRequest = enabled)
            NotificationKey.MARKETING -> copy(marketing = enabled)
        }
}

/** `PATCH /users/me/notification-settings`. 보낸 키만 바뀌어요 (null인 필드는 JSON에서 빠져요) */
@Serializable
data class NotificationSettingsPatch(
    @SerialName("appointment_invite") val appointmentInvite: Boolean? = null,
    @SerialName("result") val result: Boolean? = null,
    @SerialName("feedback_request") val feedbackRequest: Boolean? = null,
    @SerialName("marketing") val marketing: Boolean? = null,
) {
    companion object {
        fun of(
            key: NotificationKey,
            enabled: Boolean,
        ): NotificationSettingsPatch =
            when (key) {
                NotificationKey.APPOINTMENT_INVITE -> NotificationSettingsPatch(appointmentInvite = enabled)
                NotificationKey.RESULT -> NotificationSettingsPatch(result = enabled)
                NotificationKey.FEEDBACK_REQUEST -> NotificationSettingsPatch(feedbackRequest = enabled)
                NotificationKey.MARKETING -> NotificationSettingsPatch(marketing = enabled)
            }
    }
}
