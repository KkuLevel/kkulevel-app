package com.kkulevel.notify.domain

import com.fasterxml.jackson.annotation.JsonCreator
import com.fasterxml.jackson.annotation.JsonValue
import jakarta.persistence.AttributeConverter
import jakarta.persistence.Converter

/** JSON과 DB에는 소문자(`ios`, `android`)로 나가요. */
enum class DevicePlatform(
    @get:JsonValue val value: String,
) {
    IOS("ios"),
    ANDROID("android"),
    ;

    companion object {
        @JvmStatic
        @JsonCreator
        fun from(value: String): DevicePlatform =
            entries.firstOrNull { it.value == value }
                ?: throw IllegalArgumentException("platform must be one of ${entries.map { it.value }}")
    }
}

@Converter(autoApply = true)
class DevicePlatformConverter : AttributeConverter<DevicePlatform, String> {
    override fun convertToDatabaseColumn(attribute: DevicePlatform): String = attribute.value

    override fun convertToEntityAttribute(dbData: String): DevicePlatform = DevicePlatform.from(dbData)
}
