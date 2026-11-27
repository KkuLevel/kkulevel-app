package com.kkulevel.scale.domain

/** 약속 후 피드백의 답이에요. "상대들(그룹 전체)이 나보다…" (internal-api §4). */
enum class FeedbackAnswer {
    /** 더 꾸몄어. 피드백 보정값을 올려요 */
    MORE,

    /** 비슷해. 피드백 보정값을 바꾸지 않아요 */
    SIMILAR,

    /** 덜 꾸몄어. 피드백 보정값을 내려요 */
    LESS,
    ;

    /** 지금 피드백 보정값에 이 답을 반영한 값이에요 (F-4, F-5). a와 b는 바꾸지 않아요. */
    fun nextOffset(current: Double): Double {
        val moved =
            when (this) {
                MORE -> current + ScalePolicy.FEEDBACK_STEP
                SIMILAR -> current
                LESS -> current - ScalePolicy.FEEDBACK_STEP
            }
        // 0.2를 여러 번 더하면 0.6000000000000001처럼 오차가 쌓여서, 소수 둘째 자리에서 맞춰요
        val rounded = Math.round(moved * 100) / 100.0
        return rounded.coerceIn(-ScalePolicy.FEEDBACK_MAX, ScalePolicy.FEEDBACK_MAX)
    }
}
