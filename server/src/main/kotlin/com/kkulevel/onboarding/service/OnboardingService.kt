package com.kkulevel.onboarding.service

import com.kkulevel.common.error.ApiException
import com.kkulevel.common.error.ErrorCode
import com.kkulevel.onboarding.domain.LevelLabelRepository
import com.kkulevel.onboarding.domain.OnboardingRating
import com.kkulevel.onboarding.domain.OnboardingRatingRepository
import com.kkulevel.onboarding.domain.ReferenceOutfitRepository
import com.kkulevel.onboarding.dto.LevelLabelResponse
import com.kkulevel.onboarding.dto.LevelOutfitResponse
import com.kkulevel.onboarding.dto.OutfitResponse
import com.kkulevel.onboarding.dto.OutfitsResponse
import com.kkulevel.onboarding.dto.RatingItem
import com.kkulevel.onboarding.dto.SubmitRatingsResponse
import com.kkulevel.scale.dto.ScaleFitPair
import com.kkulevel.scale.service.ScaleService
import org.springframework.core.io.ClassPathResource
import org.springframework.core.io.Resource
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.OffsetDateTime
import kotlin.math.abs

/** 기준 착장 평가 (02-0, 02, 08-A 다시 매기기). */
@Service
@Transactional(readOnly = true)
class OnboardingService(
    private val outfitRepository: ReferenceOutfitRepository,
    private val levelLabelRepository: LevelLabelRepository,
    private val ratingRepository: OnboardingRatingRepository,
    private val scaleService: ScaleService,
) {
    /** 모든 사용자에게 같은 착장을 같은 순서(`display_order`)로 보여 줘요. */
    fun outfits(): OutfitsResponse =
        OutfitsResponse(
            items = outfitRepository.findAllByOrderByDisplayOrderAsc().map(OutfitResponse::from),
            levelLabels = levelLabelRepository.findAllByOrderByLevelAsc().map(LevelLabelResponse::from),
        )

    /** 착장 이미지. 시드에 적힌 클래스패스 경로에서 읽어요. */
    fun image(outfitId: Long): Resource {
        val outfit =
            outfitRepository.findByIdOrNull(outfitId)
                ?: throw ApiException(ErrorCode.NOT_FOUND, "outfit $outfitId not found")
        return ClassPathResource(outfit.imagePath).takeIf { it.exists() }
            ?: throw ApiException(ErrorCode.NOT_FOUND, "outfit $outfitId image not found")
    }

    /**
     * 05·06에서 그 레벨의 내 사진이 없을 때 보여 줄 착장이에요 (P-4, #161). 레벨 1~5마다 하나씩 줘요.
     * - 내가 그 점수를 준 착장 중 보여 주는 순서(`display_order`)가 가장 앞인 것을 골라요.
     * - 그 점수를 준 착장이 없으면 점수 차이가 가장 작은 착장이고, 차이가 같으면 낮은 점수 쪽이에요.
     * - 내가 준 점수만 쓰고 기준 레벨은 보지 않아서, 응답으로 기준 레벨을 알 수 없어요.
     * - 평가하지 않았으면 빈 목록이에요.
     */
    fun levelOutfits(userId: Long): List<LevelOutfitResponse> {
        val ratings = ratingRepository.findAllByUserId(userId)
        if (ratings.isEmpty()) return emptyList()
        val displayOrder = outfitRepository.findAll().associate { it.id to it.displayOrder }
        // 05·06 레벨 슬라이더와 같은 1~5
        return (1..5).map { level ->
            val picked =
                ratings.minWith(
                    compareBy<OnboardingRating>({ abs(it.score - level) }, { it.score }, { displayOrder[it.outfitId] ?: Int.MAX_VALUE }),
                )
            LevelOutfitResponse(level = level, imageUrl = OutfitResponse.imageUrl(picked.outfitId))
        }
    }

    /**
     * 내 점수를 전부 덮어쓰고 스케일을 다시 학습해요 (S-6, S-7). 한 트랜잭션이라
     * 학습이 안 되면(`SCALE_NOT_FITTABLE`, 점수가 전부 같음 등) 예전 점수와 스케일이 그대로 남아요.
     *
     * 같은 사용자가 동시에 보내면 하나씩 처리해서 모두 성공하고, 마지막에 커밋한 점수가 남아요.
     *
     * @throws ApiException `INVALID_REQUEST`(400) 빠지거나 중복이거나 없는 착장, `SCALE_NOT_FITTABLE`(422)
     */
    @Transactional
    fun submit(
        userId: Long,
        ratings: List<RatingItem>,
    ): SubmitRatingsResponse {
        val outfits = outfitRepository.findAll().associateBy { it.id }
        val outfitIds = ratings.map { it.outfitId }
        if (outfitIds.size != outfitIds.toSet().size) {
            throw ApiException(ErrorCode.INVALID_REQUEST, "each outfit must be rated once")
        }
        val unknown = outfitIds.filterNot(outfits::containsKey)
        if (unknown.isNotEmpty()) {
            throw ApiException(ErrorCode.INVALID_REQUEST, "outfit ${unknown.sorted()} not found")
        }
        if (outfitIds.size != outfits.size) {
            throw ApiException(ErrorCode.INVALID_REQUEST, "all ${outfits.size} reference outfits must be rated")
        }

        // 같은 사용자의 저장이 동시에 오면(버튼 두 번) 하나씩 처리해요
        ratingRepository.lockRatingsOf(RATINGS_LOCK_CLASS, Math.toIntExact(userId))
        val now = OffsetDateTime.now()
        ratingRepository.deleteAllByUserId(userId)
        ratingRepository.saveAll(ratings.map { OnboardingRating(userId, it.outfitId, it.score, now) })

        val pairs = ratings.map { ScaleFitPair(outfitId = it.outfitId, refLevel = outfits.getValue(it.outfitId).level, score = it.score) }
        scaleService.fit(userId, pairs)

        return SubmitRatingsResponse(meanOffset = pairs.map { (it.score - it.refLevel).toDouble() }.average())
    }

    companion object {
        /** advisory lock의 기능 구분 키. 온보딩 평가 저장에만 써요 */
        private const val RATINGS_LOCK_CLASS = 1
    }
}
