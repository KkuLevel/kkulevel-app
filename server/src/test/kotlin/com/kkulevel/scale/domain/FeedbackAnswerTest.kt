package com.kkulevel.scale.domain

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

class FeedbackAnswerTest {
    @Test
    fun `more는 피드백 보정값을 보정량만큼 올린다`() {
        assertEquals(0.2, FeedbackAnswer.MORE.nextOffset(0.0))
    }

    @Test
    fun `less는 피드백 보정값을 보정량만큼 내린다`() {
        assertEquals(-0.2, FeedbackAnswer.LESS.nextOffset(0.0))
    }

    @Test
    fun `similar는 피드백 보정값을 바꾸지 않는다`() {
        assertEquals(0.4, FeedbackAnswer.SIMILAR.nextOffset(0.4))
    }

    @Test
    fun `more를 여러 번 반영해도 1·0을 넘지 않는다`() {
        val offsets = generateSequence(0.0) { FeedbackAnswer.MORE.nextOffset(it) }.take(8).toList()

        assertEquals(listOf(0.0, 0.2, 0.4, 0.6, 0.8, 1.0, 1.0, 1.0), offsets)
    }

    @Test
    fun `less를 여러 번 반영해도 −1·0보다 작아지지 않는다`() {
        val offsets = generateSequence(0.0) { FeedbackAnswer.LESS.nextOffset(it) }.take(8).toList()

        assertEquals(listOf(0.0, -0.2, -0.4, -0.6, -0.8, -1.0, -1.0, -1.0), offsets)
    }

    @Test
    fun `최대 폭에서 반대 답이 오면 보정량만큼 돌아온다`() {
        assertEquals(0.8, FeedbackAnswer.LESS.nextOffset(1.0))
    }
}
