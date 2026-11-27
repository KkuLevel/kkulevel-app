package com.kkulevel.appointment.domain

import com.fasterxml.jackson.annotation.JsonValue
import jakarta.persistence.AttributeConverter
import jakarta.persistence.Converter

/** 약속 상태 (A-5). JSON과 DB에는 소문자(`collecting` 등)로 나가요. */
enum class AppointmentStatus(
    @get:JsonValue val value: String,
) {
    /** 레벨을 입력받는 중. 입장·거절·레벨 제출은 이 상태에서만 돼요 */
    COLLECTING("collecting"),

    /** 전원이 제출해 결과가 나옴. 레벨을 고칠 수 없어요 (A-7) */
    RESULTED("resulted"),

    /** 만든 사람이 취소함 */
    CANCELLED("cancelled"),

    /** 끝난 약속. 언제 바뀌는지는 아직 정하지 않았어요 (A-6) */
    DONE("done"),
    ;

    companion object {
        fun from(value: String): AppointmentStatus =
            entries.firstOrNull { it.value == value }
                ?: throw IllegalArgumentException("status must be one of ${entries.map { it.value }}")
    }
}

@Converter(autoApply = true)
class AppointmentStatusConverter : AttributeConverter<AppointmentStatus, String> {
    override fun convertToDatabaseColumn(attribute: AppointmentStatus): String = attribute.value

    override fun convertToEntityAttribute(dbData: String): AppointmentStatus = AppointmentStatus.from(dbData)
}
