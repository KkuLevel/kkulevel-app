package com.kkulevel.feedback.domain

import com.fasterxml.jackson.annotation.JsonCreator
import com.fasterxml.jackson.annotation.JsonValue
import jakarta.persistence.AttributeConverter
import jakarta.persistence.Converter

/**
 * 약속 후 피드백의 답 (F-2). "만나 보니 상대들은 나보다…". JSON과 DB에는 소문자(`more` 등)로 나가요.
 *
 * scale에도 같은 이름의 `scale.domain.FeedbackAnswer`가 있어요. 서버 컨벤션상 `domain`은 `common`만 의존해서
 * 엔티티가 쓰는 이 enum을 feedback에 따로 두고, `ScaleService.applyFeedback`을 부를 때 service에서 바꿔 넘겨요.
 */
enum class FeedbackAnswer(
    @get:JsonValue val value: String,
) {
    /** 더 꾸몄어 */
    MORE("more"),

    /** 비슷했어 */
    SIMILAR("similar"),

    /** 덜 꾸몄어 */
    LESS("less"),
    ;

    companion object {
        @JvmStatic
        @JsonCreator
        fun from(value: String): FeedbackAnswer =
            entries.firstOrNull { it.value == value }
                ?: throw IllegalArgumentException("answer must be one of ${entries.map { it.value }}")
    }
}

@Converter(autoApply = true)
class FeedbackAnswerConverter : AttributeConverter<FeedbackAnswer, String> {
    override fun convertToDatabaseColumn(attribute: FeedbackAnswer): String = attribute.value

    override fun convertToEntityAttribute(dbData: String): FeedbackAnswer = FeedbackAnswer.from(dbData)
}
