package com.kkulevel.scale.domain

import kotlin.math.floor

/**
 * 정책서에서 값이 아직 미정인 규칙을 한 곳에 모았어요. 지금 값은 #35의 제안이에요.
 * #35가 확정되면 이 파일만 고치면 돼요.
 */
object ScalePolicy {
    const val MIN_LEVEL = 1
    const val MAX_LEVEL = 5

    /**
     * 결과 레벨을 정수로 만들어요 (C-6). 0.5는 올려요: 2.5 → 3.
     * 0.8 × 3.0 − 0.2처럼 계산 오차로 2.4999…가 나와도 2.5로 보도록 아주 작은 값을 더해요.
     */
    fun roundLevel(value: Double): Int = floor(value + 0.5 + ROUNDING_EPSILON).toInt()

    /** 결과 레벨만 1~5로 잘라요. 공통 스케일로 바꾼 값은 1~5를 벗어나도 그대로 평균해요 (C-6). */
    fun clampLevel(level: Int): Int = level.coerceIn(MIN_LEVEL, MAX_LEVEL)

    private const val ROUNDING_EPSILON = 1e-9
}
