package com.kkulevel.kkulevel.data.remote

import com.kkulevel.kkulevel.data.model.LevelOutfit
import com.kkulevel.kkulevel.data.model.MeResponse
import com.kkulevel.kkulevel.data.model.OutfitsResponse
import com.kkulevel.kkulevel.data.model.SubmitRatingsRequest
import com.kkulevel.kkulevel.data.model.SubmitRatingsResponse
import com.kkulevel.kkulevel.data.model.UpdateMeRequest
import com.kkulevel.kkulevel.stub.StubItemsResponse
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.PUT

/** 서버 `OnboardingController`와 `UserController`(`PATCH /users/me`)를 불러요 */
interface OnboardingApi {
    @PATCH("users/me")
    suspend fun updateMe(
        @Body request: UpdateMeRequest,
    ): MeResponse

    /** 응답이 `items` 옆에 `level_labels`도 있어서 껍데기 없이 그대로 받아요 */
    @GET("onboarding/outfits")
    suspend fun outfits(): OutfitsResponse

    @PUT("onboarding/ratings")
    suspend fun submitRatings(
        @Body request: SubmitRatingsRequest,
    ): SubmitRatingsResponse

    @GET("onboarding/level-outfits")
    suspend fun levelOutfits(): StubItemsResponse<LevelOutfit>
}
