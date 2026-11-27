package com.kkulevel.scale.domain

/**
 * (기준 레벨 x, 내 점수 y) 쌍에 수축 최소제곱으로 `y = a·x + b`를 맞춰요 (정책서 S-6, #44).
 *
 * `a = (Sxy + λ) / (Sxx + λ)`, `b = ȳ − a·x̄`예요. λ가 0이면 최소제곱과 같고, 클수록 a가 1에 가까워져요.
 *
 * 학습할 수 없으면 null을 돌려줘요.
 * - 내 점수가 전부 같을 때 (S-8)
 * - 기준 레벨이 전부 같아서 기울기를 정할 수 없을 때
 * - a가 [MIN_A]보다 작을 때 (S-9, #20). 공통 스케일로 바꿀 때(`x = (y − b − feedback_offset) / a`) a로 나누므로,
 *   a가 0에 가까우면 값이 1~5를 크게 벗어나고 음수면 레벨 순서가 뒤집혀요.
 */
object ScaleFitter {
    /** a를 1 쪽으로 당기는 정도예요 (#44). */
    const val LAMBDA = 5.0

    /** 학습을 받아 주는 a의 하한이에요 (#20). */
    const val MIN_A = 0.3

    data class Line(
        val a: Double,
        val b: Double,
    )

    fun fit(points: List<Pair<Int, Int>>): Line? {
        if (points.size < 2) return null
        val meanX = points.map { it.first }.average()
        val meanY = points.map { it.second }.average()

        var sxx = 0.0
        var sxy = 0.0
        var syy = 0.0
        for ((x, y) in points) {
            val dx = x - meanX
            val dy = y - meanY
            sxx += dx * dx
            sxy += dx * dy
            syy += dy * dy
        }
        // 입력이 1~5 정수라 분산이 0이 아니면 0.1 이상이에요. 오차 때문에 0이 아닌 값이 나와도 거를 수 있게 비교해요
        if (sxx < EPSILON || syy < EPSILON) return null

        val a = (sxy + LAMBDA) / (sxx + LAMBDA)
        // a가 딱 0.3일 때 계산 오차로 0.29999…가 나와도 받아 줘요
        if (a < MIN_A - EPSILON) return null
        return Line(a = a, b = meanY - a * meanX)
    }

    private const val EPSILON = 1e-9
}
