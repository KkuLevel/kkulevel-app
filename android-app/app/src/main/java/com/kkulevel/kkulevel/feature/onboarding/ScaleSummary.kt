package com.kkulevel.kkulevel.feature.onboarding

import kotlin.math.abs
import kotlin.math.roundToInt

/** 02-9 요약. [meanOffset]은 같은 착장에 기준보다 평균 몇 점 높게(+)·낮게(-) 줬는지예요. */
data class ScaleSummary(val meanOffset: Double) {
    private val similar: Boolean get() = abs(meanOffset) < SIMILAR_THRESHOLD

    val valueText: String
        get() {
            if (similar) return "평균과 비슷하게"
            val tenths = (abs(meanOffset) * 10).roundToInt()
            val number = if (tenths % 10 == 0) "${tenths / 10}" else "${tenths / 10}.${tenths % 10}"
            return "평균 ${number}점 ${if (meanOffset < 0) "낮게" else "높게"}"
        }

    val explanation: String
        get() = when {
            similar -> "→ 다른 사람들과 비슷한 눈으로 꾸밈 정도를 보고 있어요"
            meanOffset < 0 -> "→ 남들이 \"꽤 꾸몄다\"고 할 옷도 나에겐 평범한 외출일 수 있어요"
            else -> "→ 남들이 평범하다고 할 옷도 나에겐 꽤 꾸민 외출일 수 있어요"
        }

    /** 막대에서 "나"의 위치. -1(왼쪽 끝)~1(오른쪽 끝), 0이 평균. */
    val position: Float get() = (meanOffset / MAX_OFFSET).coerceIn(-1.0, 1.0).toFloat()

    private companion object {
        const val SIMILAR_THRESHOLD = 0.25

        /** 1~5 척도에서 나올 수 있는 가장 큰 차이. */
        const val MAX_OFFSET = 4.0
    }
}
