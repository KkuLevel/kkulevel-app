package com.kkulevel.kkulevel.data.repository

import com.kkulevel.kkulevel.data.model.FeedbackAnswer
import com.kkulevel.kkulevel.data.model.FeedbackResponse
import com.kkulevel.kkulevel.data.model.PendingFeedback
import kotlinx.coroutines.flow.StateFlow

/**
 * 약속 후 피드백 API (07-B, 03 홈 배너).
 *
 * 대기 중인 피드백 목록은 저장소가 들고 있어요. 제출하면 목록을 다시 불러와 [pending]에 반영해요.
 */
interface FeedbackRepository {
    suspend fun clearAccountState()

    /** 피드백을 남길 지난 약속. 아직 불러오지 않았으면 null이에요. */
    val pending: StateFlow<List<PendingFeedback>?>

    /** `GET /feedback/pending`. 불러온 결과를 [pending]에 반영하고 돌려줘요. */
    suspend fun refreshPending(): List<PendingFeedback>

    /** `POST /feedback`. 약속 하나에 한 번만 돼요. */
    suspend fun submit(
        appointmentId: Long,
        answer: FeedbackAnswer,
    ): FeedbackResponse
}
