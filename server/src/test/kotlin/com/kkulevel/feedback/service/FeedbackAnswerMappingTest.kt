package com.kkulevel.feedback.service

import com.kkulevel.feedback.domain.FeedbackAnswer
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import com.kkulevel.scale.domain.FeedbackAnswer as ScaleFeedbackAnswer

class FeedbackAnswerMappingTest {
    @Test
    fun `feedback의 답은 같은 이름의 scale 답으로 바뀌고 scale의 답을 빠짐없이 하나씩 덮는다`() {
        val mapped = FeedbackAnswer.entries.associateWith { it.toScaleAnswer() }

        mapped.forEach { (answer, scale) -> assertThat(scale.name).isEqualTo(answer.name) }
        assertThat(mapped.values).containsExactlyInAnyOrderElementsOf(ScaleFeedbackAnswer.entries)
    }
}
