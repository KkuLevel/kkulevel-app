package com.kkulevel.notify.domain

import jakarta.persistence.AttributeConverter
import jakarta.persistence.Converter

/**
 * DB와 푸시 `data.type`에는 소문자(`submitted` 등)로 나가요.
 * [screen]은 앱이 푸시를 탭했을 때 이동할 화면이에요 (Android 앱 `push/KkuPush.kt`의 `pushDestination`과 같은 값).
 */
enum class NotificationType(
    val value: String,
    val screen: String,
) {
    /** 누군가 레벨을 입력함 → 05 레벨 입력 */
    SUBMITTED("submitted", "level_input"),

    /** 전원 제출로 결과가 나옴 → 06 결과 */
    RESULT("result", "result"),

    /** 약속 다음 날 피드백 요청 → 07-B 피드백 */
    FEEDBACK_REQUEST("feedback_request", "feedback"),

    /** 누가 나에게 친구 요청을 보냄 → 09 친구 탭. 약속과 상관없어서 `appointment_id`가 없어요 */
    FRIEND_REQUEST("friend_request", "friends"),
    ;

    companion object {
        fun from(value: String): NotificationType =
            entries.firstOrNull { it.value == value }
                ?: throw IllegalArgumentException("type must be one of ${entries.map { it.value }}")
    }
}

@Converter(autoApply = true)
class NotificationTypeConverter : AttributeConverter<NotificationType, String> {
    override fun convertToDatabaseColumn(attribute: NotificationType): String = attribute.value

    override fun convertToEntityAttribute(dbData: String): NotificationType = NotificationType.from(dbData)
}
