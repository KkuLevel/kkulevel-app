package com.kkulevel.kkulevel.data.server

import com.kkulevel.kkulevel.data.model.LevelOutfit
import com.kkulevel.kkulevel.data.model.MeResponse
import com.kkulevel.kkulevel.data.model.OutfitsResponse
import com.kkulevel.kkulevel.data.model.RatingItem
import com.kkulevel.kkulevel.data.model.SubmitRatingsRequest
import com.kkulevel.kkulevel.data.model.SubmitRatingsResponse
import com.kkulevel.kkulevel.data.model.UpdateMeRequest
import com.kkulevel.kkulevel.data.remote.OnboardingApi
import com.kkulevel.kkulevel.data.repository.OnboardingRepository

/** 서버 온보딩 API예요 */
class ServerOnboardingRepository(
    private val api: OnboardingApi,
) : OnboardingRepository {
    override suspend fun updateMe(request: UpdateMeRequest): MeResponse = api.updateMe(request)

    override suspend fun getOutfits(): OutfitsResponse = api.outfits()

    override suspend fun submitRatings(ratings: List<RatingItem>): SubmitRatingsResponse = api.submitRatings(SubmitRatingsRequest(ratings))

    override suspend fun getLevelOutfits(): List<LevelOutfit> = api.levelOutfits().items
}
