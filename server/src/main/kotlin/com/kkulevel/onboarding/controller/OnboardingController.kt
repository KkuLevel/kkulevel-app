package com.kkulevel.onboarding.controller

import com.kkulevel.common.auth.LoginUser
import com.kkulevel.common.dto.ItemsResponse
import com.kkulevel.onboarding.dto.LevelOutfitResponse
import com.kkulevel.onboarding.dto.OutfitsResponse
import com.kkulevel.onboarding.dto.SubmitRatingsRequest
import com.kkulevel.onboarding.dto.SubmitRatingsResponse
import com.kkulevel.onboarding.service.OnboardingService
import io.swagger.v3.oas.annotations.Operation
import jakarta.validation.Valid
import org.springframework.core.io.Resource
import org.springframework.http.CacheControl
import org.springframework.http.MediaType
import org.springframework.http.MediaTypeFactory
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.time.Duration

/** 기준 착장 평가 (02-0, 02, 08-A 다시 매기기). 모두 로그인이 필요해요. */
@RestController
@RequestMapping("/onboarding")
class OnboardingController(
    private val onboardingService: OnboardingService,
) {
    @GetMapping("/outfits")
    fun outfits(
        @Suppress("UNUSED_PARAMETER") @LoginUser userId: Long,
    ): OutfitsResponse = onboardingService.outfits()

    /** 시드 이미지라 바뀌지 않아서 오래 캐시해도 돼요. */
    @GetMapping("/outfits/{id}/image")
    fun image(
        @Suppress("UNUSED_PARAMETER") @LoginUser userId: Long,
        @PathVariable id: Long,
    ): ResponseEntity<Resource> {
        val image = onboardingService.image(id)
        return ResponseEntity
            .ok()
            .contentType(MediaTypeFactory.getMediaType(image).orElse(MediaType.APPLICATION_OCTET_STREAM))
            .cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePrivate())
            .body(image)
    }

    @Operation(
        summary = "레벨별 기준 착장 (05·06)",
        description =
            "그 레벨의 내 사진이 없을 때 대신 보여 줄 착장을 레벨 1~5마다 하나씩 줘요. 내가 그 점수를 준 착장 중 보여 주는 순서가 " +
                "가장 앞인 것이고, 없으면 점수가 가장 가까운 착장(같으면 낮은 점수 쪽)이에요. 기준 레벨은 담지 않아요. " +
                "평가하지 않았으면 빈 items예요.",
    )
    @GetMapping("/level-outfits")
    fun levelOutfits(
        @LoginUser userId: Long,
    ): ItemsResponse<LevelOutfitResponse> = ItemsResponse(onboardingService.levelOutfits(userId))

    @PutMapping("/ratings")
    fun submitRatings(
        @LoginUser userId: Long,
        @Valid @RequestBody request: SubmitRatingsRequest,
    ): SubmitRatingsResponse = onboardingService.submit(userId, request.ratings)
}
