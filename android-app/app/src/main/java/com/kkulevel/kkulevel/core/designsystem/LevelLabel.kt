package com.kkulevel.kkulevel.core.designsystem

/** 서버의 상황별 예시와 무관하게 모든 화면에 같은 꾸밈 정도를 표시해요. */
fun levelLabel(level: Int): String = when (level) {
    1 -> "최대한 편하게"
    2 -> "가볍게 꾸미기"
    3 -> "적당히 신경 쓰기"
    4 -> "확실히 차려입기"
    5 -> "오늘은 제대로"
    else -> throw IllegalArgumentException("level must be in 1..5: $level")
}
