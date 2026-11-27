package com.kkulevel.scale.domain

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** 정책서 §7 계산 예시 1의 세 사용자로 확인해요. 기준 착장은 기준 레벨 1~5에 한 장씩이에요. */
class ScaleFitterTest {
    private fun fit(vararg scores: Int) = ScaleFitter.fit(scores.mapIndexed { i, score -> (i + 1) to score })

    private fun assertLine(
        expectedA: Double,
        expectedB: Double,
        line: ScaleFitter.Line?,
    ) {
        assertNotNull(line)
        assertEquals(expectedA, line.a, 1e-9)
        assertEquals(expectedB, line.b, 1e-9)
    }

    @Test
    fun `기준과 같게 매긴 가는 a 1·0, b 0·0이다`() {
        // Sxy = 10 → a = (10 + 5) / (10 + 5) = 1
        assertLine(1.0, 0.0, fit(1, 2, 3, 4, 5))
    }

    @Test
    fun `박하게 매긴 나는 a 13÷15, b −0·4다`() {
        // Sxy = 8 → a = 13 / 15, b = 2.2 − 3a = −0.4
        assertLine(13.0 / 15, -0.4, fit(1, 1, 2, 3, 4))
    }

    @Test
    fun `후하게 매긴 다는 a 13÷15, b 1·2다`() {
        // Sxy = 8 → a = 13 / 15, b = 3.8 − 3a = 1.2
        assertLine(13.0 / 15, 1.2, fit(2, 3, 4, 5, 5))
    }

    @Test
    fun `기준 레벨마다 착장이 여러 장이어도 수축 최소제곱으로 맞춘다`() {
        val points = listOf(1 to 1, 1 to 2, 3 to 3, 3 to 4, 5 to 5, 5 to 5)
        // x̄ = 3, ȳ = 10/3, Sxx = 16, Sxy = 14 → a = 19 / 21, b = 10/3 − 3a
        assertLine(19.0 / 21, 10.0 / 3 - 3 * 19.0 / 21, ScaleFitter.fit(points))
    }

    @Test
    fun `내 점수가 전부 같으면 학습할 수 없다`() {
        assertNull(fit(3, 3, 3, 3, 3))
    }

    @Test
    fun `점수가 기준 레벨과 상관없이 흩어져도 a가 0·3 이상이면 학습한다`() {
        // ȳ = 2.6, Sxy = 0 → 최소제곱이면 a = 0이지만, 수축하면 a = 5 / 15 = 1/3, b = 2.6 − 1 = 1.6
        assertLine(1.0 / 3, 1.6, fit(3, 1, 5, 1, 3))
    }

    @Test
    fun `기준 레벨과 반대로 매겨 a가 음수면 학습할 수 없다`() {
        // Sxy = −10 → a = −5 / 15
        assertNull(fit(5, 4, 3, 2, 1))
    }

    @Test
    fun `a가 0·3보다 작으면 학습할 수 없다`() {
        // Sxy = −1 → a = 4 / 15 ≈ 0.267
        assertNull(fit(3, 4, 3, 3, 3))
    }

    @Test
    fun `기준 레벨이 전부 같으면 학습할 수 없다`() {
        assertNull(ScaleFitter.fit(listOf(3 to 1, 3 to 5)))
    }

    @Test
    fun `쌍이 두 개보다 적으면 학습할 수 없다`() {
        assertNull(ScaleFitter.fit(listOf(1 to 1)))
        assertNull(ScaleFitter.fit(emptyList()))
    }
}
