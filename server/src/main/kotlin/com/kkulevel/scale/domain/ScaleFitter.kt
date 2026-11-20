package com.kkulevel.scale.domain

import kotlin.math.abs

/**
 * (기준 레벨 x, 내 점수 y) 쌍에 최소제곱으로 `y = a·x + b`를 맞춰요 (정책서 S-6).
 *
 * 내 점수가 전부 같으면(S-8) 학습할 수 없어서 null을 돌려줘요.
 * 기준 레벨이 전부 같아도 기울기를 정할 수 없어서 null이에요.
 * a가 0이면 공통 스케일로 바꿀 때(`x = (y − b − feedback_offset) / a`) 0으로 나누게 돼서 null이에요.
 * a가 0에 가깝거나 음수일 때의 임계값(S-9)은 #20에서 정하는 중이라 아직 거르지 않아요.
 */
object ScaleFitter {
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
        if (sxx < EPSILON || syy < EPSILON || abs(sxy) < EPSILON) return null

        val a = sxy / sxx
        return Line(a = a, b = meanY - a * meanX)
    }

    private const val EPSILON = 1e-9
}
