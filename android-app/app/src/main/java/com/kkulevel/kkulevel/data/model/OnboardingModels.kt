package com.kkulevel.kkulevel.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * `GET /onboarding/outfits`의 응답. 다른 목록과 달리 `items` 옆에 `level_labels`가 같이 와서
 * 공통 `{"items": [...]}` 처리로는 다 받을 수 없어요. 이 모델이 응답 전체예요.
 */
@Serializable
data class OutfitsResponse(
    @SerialName("items") val items: List<ReferenceOutfit>,
    @SerialName("level_labels") val levelLabels: List<LevelLabel> = emptyList(),
)

/** 기준 착장 하나. 서버는 기준 레벨을 주지 않아요. */
@Serializable
data class ReferenceOutfit(
    @SerialName("id") val id: Long,
    /** 서버 base URL 뒤에 붙이는 경로 */
    @SerialName("image_url") val imageUrl: String,
    @SerialName("tags") val tags: List<String> = emptyList(),
    @SerialName("display_order") val displayOrder: Int,
)

/** 02의 레벨 구간 문구 */
@Serializable
data class LevelLabel(
    @SerialName("level") val level: Int,
    @SerialName("label") val label: String,
)

/** `GET /onboarding/level-outfits`의 한 줄. 그 레벨의 내 사진이 없을 때 대신 보여 줘요. */
@Serializable
data class LevelOutfit(
    @SerialName("level") val level: Int,
    @SerialName("image_url") val imageUrl: String,
)

/** `PUT /onboarding/ratings` */
@Serializable
data class SubmitRatingsRequest(
    @SerialName("ratings") val ratings: List<RatingItem>,
)

@Serializable
data class RatingItem(
    @SerialName("outfit_id") val outfitId: Long,
    /** 1~5 */
    @SerialName("score") val score: Int,
)

/** `PUT /onboarding/ratings`의 응답. 같은 착장에 기준보다 평균 몇 점 높게(+)·낮게(-) 줬는지예요. */
@Serializable
data class SubmitRatingsResponse(
    @SerialName("mean_offset") val meanOffset: Double,
)
