package com.kkulevel.appointment.domain

import com.fasterxml.jackson.annotation.JsonValue
import jakarta.persistence.AttributeConverter
import jakarta.persistence.Converter

/** 초대 코드로 들어온 사람의 응답 (A-4). JSON과 DB에는 소문자로 나가요. */
enum class ParticipantStatus(
    @get:JsonValue val value: String,
) {
    /** 참여 중. 참여 인원과 결과 계산에는 이 상태만 들어가요 */
    JOINED("joined"),

    /** 미리보기에서 거절함 */
    DECLINED("declined"),
    ;

    companion object {
        fun from(value: String): ParticipantStatus =
            entries.firstOrNull { it.value == value }
                ?: throw IllegalArgumentException("status must be one of ${entries.map { it.value }}")
    }
}

@Converter(autoApply = true)
class ParticipantStatusConverter : AttributeConverter<ParticipantStatus, String> {
    override fun convertToDatabaseColumn(attribute: ParticipantStatus): String = attribute.value

    override fun convertToEntityAttribute(dbData: String): ParticipantStatus = ParticipantStatus.from(dbData)
}
