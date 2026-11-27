package com.kkulevel.scale.domain

/** 선택 레벨로 공통 레벨과 참여자별 결과 레벨을 계산해요 (정책서 C-3~C-5). DB에는 쓰지 않아요. */
object CommonLevelCalculator {
    data class Result(
        val commonScore: Double,
        /** 입력과 같은 순서의 결과 레벨이에요. */
        val resultLevels: List<Int>,
    )

    /** 선택 레벨 y를 공통 스케일로 바꿔요: `x = (y − b − feedback_offset) / a` (C-3). */
    fun toCommonScale(
        scale: UserScale,
        selectedLevel: Int,
    ): Double = (selectedLevel - scale.b - scale.feedbackOffset) / scale.a

    /** 공통 레벨을 내 스케일로 되돌려 1~5 결과 레벨로 만들어요: `round(a·common_score + b + feedback_offset)` (C-5). */
    fun toResultLevel(
        scale: UserScale,
        commonScore: Double,
    ): Int = ScalePolicy.clampLevel(ScalePolicy.roundLevel(scale.a * commonScore + scale.b + scale.feedbackOffset))

    /** @param inputs (내 스케일, 선택 레벨). 비어 있으면 안 돼요. */
    fun calculate(inputs: List<Pair<UserScale, Int>>): Result {
        require(inputs.isNotEmpty()) { "inputs must not be empty" }
        // 인원수와 상관없이 평균해요 (C-4)
        val commonScore = inputs.map { (scale, level) -> toCommonScale(scale, level) }.average()
        return Result(
            commonScore = commonScore,
            resultLevels = inputs.map { (scale, _) -> toResultLevel(scale, commonScore) },
        )
    }
}
