package com.kkulevel.friend.domain

import com.fasterxml.jackson.annotation.JsonValue
import jakarta.persistence.AttributeConverter
import jakarta.persistence.Converter

/** 두 사람 사이의 관계. JSON과 DB에는 소문자로 나가요. */
enum class FriendshipStatus(
    @get:JsonValue val value: String,
) {
    /** 요청을 보냈고 받은 사람이 아직 답하지 않음 */
    PENDING("pending"),

    /** 받은 사람이 수락해서 서로 친구 */
    ACCEPTED("accepted"),

    /** 한쪽이 차단함. 그동안 둘 사이에는 요청을 보낼 수 없어요 */
    BLOCKED("blocked"),
    ;

    companion object {
        fun from(value: String): FriendshipStatus =
            entries.firstOrNull { it.value == value }
                ?: throw IllegalArgumentException("status must be one of ${entries.map { it.value }}")
    }
}

@Converter(autoApply = true)
class FriendshipStatusConverter : AttributeConverter<FriendshipStatus, String> {
    override fun convertToDatabaseColumn(attribute: FriendshipStatus): String = attribute.value

    override fun convertToEntityAttribute(dbData: String): FriendshipStatus = FriendshipStatus.from(dbData)
}
