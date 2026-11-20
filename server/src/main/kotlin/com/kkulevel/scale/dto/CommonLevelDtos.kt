package com.kkulevel.scale.dto

/** `ScaleService.computeCommonLevel`의 입력 한 줄이에요 (internal-api §2). `level`은 참여자가 제출한 선택 레벨이에요. */
data class CommonLevelParticipant(
    val userId: Long,
    val level: Int,
)

/** `ScaleService.computeCommonLevel`의 결과예요 (internal-api §2). `results`는 입력과 같은 순서예요. */
data class CommonLevelResult(
    val appointmentId: Long,
    val commonScore: Double,
    val results: List<ParticipantResultLevel>,
)

data class ParticipantResultLevel(
    val userId: Long,
    val resultLevel: Int,
)
