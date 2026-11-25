package com.kkulevel.scale.dto

/**
 * `ScaleService.fit`의 입력 한 줄이에요 (internal-api §1).
 * `refLevel`은 기준 착장의 기준 레벨, `score`는 사용자가 매긴 내 점수예요. 둘 다 1~5예요.
 */
data class ScaleFitPair(
    val outfitId: Long,
    val refLevel: Int,
    val score: Int,
)
