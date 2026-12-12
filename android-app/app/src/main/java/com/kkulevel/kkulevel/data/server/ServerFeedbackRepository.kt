package com.kkulevel.kkulevel.data.server

import com.kkulevel.kkulevel.data.model.FeedbackAnswer
import com.kkulevel.kkulevel.data.model.FeedbackResponse
import com.kkulevel.kkulevel.data.model.PendingFeedback
import com.kkulevel.kkulevel.data.model.SubmitFeedbackRequest
import com.kkulevel.kkulevel.data.remote.FeedbackApi
import com.kkulevel.kkulevel.data.repository.SharedStateFeedbackRepository

/** 서버 피드백 API예요. 상태와 다시 불러오기 규칙은 [SharedStateFeedbackRepository]가 해요. */
class ServerFeedbackRepository(
    private val api: FeedbackApi,
) : SharedStateFeedbackRepository() {
    override suspend fun fetchPending(): List<PendingFeedback> = api.pending().items

    override suspend fun submitFeedback(
        appointmentId: Long,
        answer: FeedbackAnswer,
    ): FeedbackResponse = api.submit(SubmitFeedbackRequest(appointmentId, answer))
}
