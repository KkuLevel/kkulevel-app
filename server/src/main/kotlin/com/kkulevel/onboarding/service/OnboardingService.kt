package com.kkulevel.onboarding.service

import com.kkulevel.common.error.ApiException
import com.kkulevel.common.error.ErrorCode
import com.kkulevel.onboarding.domain.LevelLabelRepository
import com.kkulevel.onboarding.domain.OnboardingRating
import com.kkulevel.onboarding.domain.OnboardingRatingRepository
import com.kkulevel.onboarding.domain.ReferenceOutfitRepository
import com.kkulevel.onboarding.dto.LevelLabelResponse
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
     * 내 점수를 전부 덮어쓰고 스케일을 다시 학습해요 (S-6, S-7). 한 트랜잭션이라
     * 학습이 안 되면(`SCALE_NOT_FITTABLE`, 점수가 전부 같음 등) 예전 점수와 스케일이 그대로 남아요.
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
        if (outfitIds.toSet() != outfits.keys) {
            throw ApiException(ErrorCode.INVALID_REQUEST, "all ${outfits.size} reference outfits must be rated")
        }

        val now = OffsetDateTime.now()
        ratingRepository.deleteAllByUserId(userId)
        ratingRepository.saveAll(ratings.map { OnboardingRating(userId, it.outfitId, it.score, now) })

        val pairs = ratings.map { ScaleFitPair(outfitId = it.outfitId, refLevel = outfits.getValue(it.outfitId).level, score = it.score) }
        scaleService.fit(userId, pairs)

        return SubmitRatingsResponse(meanOffset = pairs.map { (it.score - it.refLevel).toDouble() }.average())
    }
}
