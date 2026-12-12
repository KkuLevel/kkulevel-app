package com.kkulevel.kkulevel.data.fake

import com.kkulevel.kkulevel.core.network.KkuApiException
import com.kkulevel.kkulevel.data.model.LevelLabel
import com.kkulevel.kkulevel.data.model.LevelOutfit
import com.kkulevel.kkulevel.data.model.LoginType
import com.kkulevel.kkulevel.data.model.MeResponse
import com.kkulevel.kkulevel.data.model.OutfitsResponse
import com.kkulevel.kkulevel.data.model.PhotoLimits
import com.kkulevel.kkulevel.data.model.RatingItem
import com.kkulevel.kkulevel.data.model.ReferenceOutfit
import com.kkulevel.kkulevel.data.model.SubmitRatingsResponse
import com.kkulevel.kkulevel.data.model.UpdateMeRequest
import com.kkulevel.kkulevel.data.repository.OnboardingRepository
import kotlin.math.abs

/** 메모리에만 저장하는 온보딩 저장소예요. 기준 착장 15개와 레벨 구간 문구를 줘요. */
class FakeOnboardingRepository(
    private val latencyMillis: Long = 0,
) : OnboardingRepository {
    private val lock = Any()
    private var me =
        MeResponse(
            id = FAKE_ME,
            nickname = null,
            profileImagePath = null,
            loginType = LoginType.KAKAO,
            onboarded = false,
            termsAgreed = false,
        )

    /** 내가 매긴 점수 (착장 id → 점수) */
    private var scores = mapOf<Long, Int>()

    override suspend fun updateMe(request: UpdateMeRequest): MeResponse {
        fakeLatency(latencyMillis)
        val nickname = request.nickname?.trim()
        if (nickname != null && nickname.length !in 2..10) throw KkuApiException("INVALID_REQUEST", 400)
        return synchronized(lock) {
            me =
                me.copy(
                    nickname = nickname ?: me.nickname,
                    profileImagePath = request.profileImagePath ?: me.profileImagePath,
                    termsAgreed = me.termsAgreed || request.termsAgreed == true,
                )
            me
        }
    }

    override suspend fun getOutfits(): OutfitsResponse {
        fakeLatency(latencyMillis)
        return OutfitsResponse(
            items =
                outfits.mapIndexed { index, outfit ->
                    ReferenceOutfit(
                        id = outfit.id,
                        imageUrl = outfit.imageUrl,
                        tags = outfit.tags,
                        displayOrder = index + 1,
                    )
                },
            levelLabels = LEVEL_LABELS.map { (level, label) -> LevelLabel(level, label) },
        )
    }

    override suspend fun submitRatings(ratings: List<RatingItem>): SubmitRatingsResponse {
        fakeLatency(latencyMillis)
        if (ratings.isEmpty() || ratings.any { it.score !in 1..5 }) throw KkuApiException("INVALID_REQUEST", 400)
        val byId = outfits.associateBy { it.id }
        // 모든 기준 착장을 한 번씩 매겨야 해요
        if (ratings.map { it.outfitId }.toSet() != byId.keys || ratings.size != byId.size) {
            throw KkuApiException("INVALID_REQUEST", 400)
        }
        // 점수가 전부 같으면 스케일을 만들 수 없어요
        if (ratings.map { it.score }.toSet().size < 2) throw KkuApiException("SCALE_NOT_FITTABLE", 422)
        synchronized(lock) {
            scores = ratings.associate { it.outfitId to it.score }
            me = me.copy(onboarded = true)
        }
        // 서버만 아는 기준 레벨과의 차이예요
        val meanOffset = ratings.sumOf { it.score - byId.getValue(it.outfitId).refLevel }.toDouble() / ratings.size
        return SubmitRatingsResponse(meanOffset)
    }

    override suspend fun getLevelOutfits(): List<LevelOutfit> {
        fakeLatency(latencyMillis)
        val rated = synchronized(lock) { scores }
        if (rated.isEmpty()) return emptyList()
        // 그 점수를 준 착장 중 보여 주는 순서가 앞선 것, 없으면 점수가 가장 가까운(같으면 낮은 쪽) 착장
        return PhotoLimits.levels.map { level ->
            val score = rated.values.distinct().sortedWith(compareBy({ abs(it - level) }, { it })).first()
            val outfit = outfits.first { rated[it.id] == score }
            LevelOutfit(level, outfit.imageUrl)
        }
    }

    private class FakeOutfit(
        val id: Long,
        val refLevel: Int,
        val tags: List<String>,
    ) {
        val imageUrl = "/onboarding/outfits/$id/image"
    }

    private companion object {
        val LEVEL_LABELS =
            listOf(
                1 to "집 앞 편의점",
                2 to "가벼운 외출",
                3 to "꽤 신경 쓴 외출",
                4 to "힘 준 외출",
                5 to "꾸꾸꾸꾸꾸",
            )

        // 보여 주는 순서대로. 레벨이 섞이게 놓았어요
        val outfits =
            listOf(
                1 to listOf("후드티", "조거팬츠", "슬리퍼"),
                3 to listOf("셔츠", "슬랙스", "로퍼"),
                2 to listOf("맨투맨", "청바지", "운동화"),
                4 to listOf("원피스", "샌들"),
                3 to listOf("니트", "치노 팬츠", "스니커즈"),
                5 to listOf("블레이저", "슬랙스", "구두"),
                1 to listOf("반팔티", "반바지"),
                4 to listOf("셔츠", "청바지", "로퍼"),
                2 to listOf("가디건", "데님 팬츠", "스니커즈"),
                5 to listOf("트렌치코트", "니트", "앵클부츠"),
                3 to listOf("원피스", "플랫슈즈"),
                2 to listOf("폴로티", "면바지", "로퍼"),
                4 to listOf("자켓", "슬랙스", "더비 슈즈"),
                1 to listOf("트레이닝복", "크록스"),
                5 to listOf("정장 재킷", "와이드 팬츠", "하이힐"),
            ).mapIndexed { index, (level, tags) -> FakeOutfit(index + 1L, level, tags) }
    }
}
