package com.kkulevel.onboarding.dto

import com.kkulevel.onboarding.domain.LevelLabel
import com.kkulevel.onboarding.domain.ReferenceOutfit
import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotEmpty

/**
 * `GET /onboarding/outfits` 응답. 목록 규칙대로 `items`에 착장을 담고, 02 구간 문구(`level_labels`)를 같이 줘요 (auth-contract Q9).
 * 기준 레벨은 넣지 않아요.
 */
data class OutfitsResponse(
    val items: List<OutfitResponse>,
    val levelLabels: List<LevelLabelResponse>,
)

/** `image_url`은 서버 base URL 뒤에 붙이는 경로예요. 이미지를 받을 때도 `Authorization` 헤더가 필요해요. */
data class OutfitResponse(
    val id: Long,
    val imageUrl: String,
    val tags: List<String>,
    val displayOrder: Int,
) {
    companion object {
        fun from(outfit: ReferenceOutfit) =
            OutfitResponse(
                id = outfit.id,
                imageUrl = "/onboarding/outfits/${outfit.id}/image",
                tags = outfit.tagList,
                displayOrder = outfit.displayOrder,
            )
    }
}

data class LevelLabelResponse(
    val level: Int,
    val label: String,
) {
    companion object {
        fun from(label: LevelLabel) = LevelLabelResponse(level = label.level, label = label.label)
    }
}

/** `PUT /onboarding/ratings` 요청. 모든 기준 착장을 한 번씩 담아요. */
data class SubmitRatingsRequest(
    @field:NotEmpty @field:Valid
    val ratings: List<RatingItem>,
)

data class RatingItem(
    val outfitId: Long,
    @field:Min(1) @field:Max(5)
    val score: Int,
)

/**
 * `PUT /onboarding/ratings` 응답 (02-9 요약, auth-contract Q10 제안).
 * 같은 착장에 기준보다 평균 몇 점 높게(+)·낮게(-) 줬는지예요. 착장별 기준 레벨은 알려 주지 않아요.
 */
data class SubmitRatingsResponse(
    val meanOffset: Double,
)
