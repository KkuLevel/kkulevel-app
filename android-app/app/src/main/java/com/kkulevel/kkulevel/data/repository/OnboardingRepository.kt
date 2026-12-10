package com.kkulevel.kkulevel.data.repository

import com.kkulevel.kkulevel.data.model.LevelOutfit
import com.kkulevel.kkulevel.data.model.MeResponse
import com.kkulevel.kkulevel.data.model.OutfitsResponse
import com.kkulevel.kkulevel.data.model.RatingItem
import com.kkulevel.kkulevel.data.model.SubmitRatingsResponse
import com.kkulevel.kkulevel.data.model.UpdateMeRequest

/** 가입 뒤 흐름: 닉네임·약관 (01-C), 기준 착장 평가 (02), 레벨별 기준 착장 (05·06). */
interface OnboardingRepository {
    /** `PATCH /users/me`. Flutter에서는 auth 저장소에 있었지만 Android에서는 01-C가 온보딩 흐름이라 여기에 둬요. */
    suspend fun updateMe(request: UpdateMeRequest): MeResponse

    /** `GET /onboarding/outfits`. 기준 착장과 레벨 구간 문구. */
    suspend fun getOutfits(): OutfitsResponse

    /** `PUT /onboarding/ratings`. 모든 기준 착장의 점수를 한 번에 덮어써요. */
    suspend fun submitRatings(ratings: List<RatingItem>): SubmitRatingsResponse

    /** `GET /onboarding/level-outfits`. 평가하지 않았으면 빈 목록이에요. */
    suspend fun getLevelOutfits(): List<LevelOutfit>
}
