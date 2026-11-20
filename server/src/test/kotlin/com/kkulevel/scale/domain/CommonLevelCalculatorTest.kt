package com.kkulevel.scale.domain

import org.junit.jupiter.api.Test
import java.time.OffsetDateTime
import kotlin.test.assertEquals

/** 정책서 §7 계산 예시 1, 2로 확인해요. */
class CommonLevelCalculatorTest {
    private fun scale(
        a: Double,
        b: Double,
        feedbackOffset: Double = 0.0,
    ) = UserScale(userId = 0, a = a, b = b, feedbackOffset = feedbackOffset, updatedAt = OffsetDateTime.now())

    private val ga = scale(1.0, 0.0)
    private val na = scale(0.8, -0.2)
    private val da = scale(0.8, 1.4)

    @Test
    fun `예시 1 세 사람이 모두 3을 고르면 공통 레벨 3·0, 결과 레벨 3, 2, 4다`() {
        val result = CommonLevelCalculator.calculate(listOf(ga to 3, na to 3, da to 3))

        assertEquals(3.0, result.commonScore, 1e-9)
        assertEquals(listOf(3, 2, 4), result.resultLevels)
    }

    @Test
    fun `예시 1 공통 스케일로 바꾸면 가 3·0, 나 4·0, 다 2·0이다`() {
        assertEquals(3.0, CommonLevelCalculator.toCommonScale(ga, 3), 1e-9)
        assertEquals(4.0, CommonLevelCalculator.toCommonScale(na, 3), 1e-9)
        assertEquals(2.0, CommonLevelCalculator.toCommonScale(da, 3), 1e-9)
    }

    @Test
    fun `예시 2 피드백 보정값이 있고 5를 넘으면 공통 레벨 5·25, 결과 레벨 4, 5다`() {
        val daWithFeedback = scale(0.8, 1.4, feedbackOffset = 0.4)

        val result = CommonLevelCalculator.calculate(listOf(na to 5, daWithFeedback to 5))

        // 나의 x는 6.5로 5를 넘지만 그대로 평균해요
        assertEquals(5.25, result.commonScore, 1e-9)
        // 다의 계산값 6.0은 5로 잘려요
        assertEquals(listOf(4, 5), result.resultLevels)
    }

    @Test
    fun `계산값이 1보다 작으면 결과 레벨은 1이다`() {
        // 1.0 × 1.0 − 2.0 = −1.0
        assertEquals(1, CommonLevelCalculator.toResultLevel(scale(1.0, -2.0), 1.0))
    }

    @Test
    fun `계산값이 0·5로 끝나면 올린다`() {
        assertEquals(3, CommonLevelCalculator.toResultLevel(ga, 2.5))
        assertEquals(2, CommonLevelCalculator.toResultLevel(ga, 2.49))
    }

    @Test
    fun `계산 오차로 2·4999…가 나와도 2·5로 보고 올린다`() {
        // double로 0.7 × 3.0 + 0.4를 계산하면 2.4999999999999996이에요
        assertEquals(2.4999999999999996, 0.7 * 3.0 + 0.4)
        assertEquals(3, CommonLevelCalculator.toResultLevel(scale(0.7, 0.4), 3.0))
    }

    @Test
    fun `참여자가 한 명이면 자기 선택 레벨이 그대로 결과 레벨이다`() {
        val result = CommonLevelCalculator.calculate(listOf(na to 2))

        assertEquals(listOf(2), result.resultLevels)
    }
}
