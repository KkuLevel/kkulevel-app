package com.kkulevel.kkulevel.data.remote

import com.kkulevel.kkulevel.data.model.FeedbackResponse
import com.kkulevel.kkulevel.data.model.PendingFeedback
import com.kkulevel.kkulevel.data.model.SubmitFeedbackRequest
import com.kkulevel.kkulevel.stub.StubItemsResponse
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

/** 서버 `FeedbackController`와 경로·메서드가 같아요 */
interface FeedbackApi {
    @GET("feedback/pending")
    suspend fun pending(): StubItemsResponse<PendingFeedback>

    @POST("feedback")
    suspend fun submit(
        @Body request: SubmitFeedbackRequest,
    ): FeedbackResponse
}
