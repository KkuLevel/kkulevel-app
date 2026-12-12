package com.kkulevel.scale.domain

import kotlin.math.floor

/**
 * #35에서 정한 계산 값을 한 곳에 모았어요 (정책서 C-6, F-6).
 */
object ScalePolicy {
    const val MIN_LEVEL = 1
    const val MAX_LEVEL = 5

    /** 피드백 한 번에 피드백 보정값이 움직이는 양이에요 (F-6). */
    const val FEEDBACK_STEP = 0.2

    /** 피드백 보정값은 −1.0~+1.0 안에 있어요 (F-6). 본인의 결과 레벨은 피드백으로 한 단계를 넘게 달라지지 않아요. 다른 참여자의 결과는 그 사람의 a에 따라 더 움직일 수 있어요. */
    const val FEEDBACK_MAX = 1.0

    /**
     * 결과 레벨을 정수로 만들어요 (C-6). 0.5는 올려요: 2.5 → 3.
     * 0.8 × 3.0 − 0.2처럼 계산 오차로 2.4999…가 나와도 2.5로 보도록 아주 작은 값을 더해요.
     */
    fun roundLevel(value: Double): Int = floor(value + 0.5 + ROUNDING_EPSILON).toInt()

    /** 결과 레벨만 1~5로 잘라요. 공통 스케일로 바꾼 값은 1~5를 벗어나도 그대로 평균해요 (C-6). */
    fun clampLevel(level: Int): Int = level.coerceIn(MIN_LEVEL, MAX_LEVEL)

    private const val ROUNDING_EPSILON = 1e-9
}
