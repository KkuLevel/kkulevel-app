package com.kkulevel.feedback.service

import com.kkulevel.feedback.domain.FeedbackAnswer
import com.kkulevel.scale.domain.FeedbackAnswer as ScaleFeedbackAnswer

/** `ScaleService.applyFeedback`에 넘길 scale의 답으로 바꿔요. 답이 늘면 `when`이 컴파일 오류로 알려 줘요. */
internal fun FeedbackAnswer.toScaleAnswer(): ScaleFeedbackAnswer =
    when (this) {
        FeedbackAnswer.MORE -> ScaleFeedbackAnswer.MORE
        FeedbackAnswer.SIMILAR -> ScaleFeedbackAnswer.SIMILAR
        FeedbackAnswer.LESS -> ScaleFeedbackAnswer.LESS
    }
