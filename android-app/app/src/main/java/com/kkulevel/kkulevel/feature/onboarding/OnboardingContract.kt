package com.kkulevel.kkulevel.feature.onboarding

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/*
 * 임시 계약. #191(API 모델·저장소)이 병합되면 그쪽 타입으로 바꿔요.
 */

/** 기준 레벨은 서버가 주지 않아요. 필드를 만들지 마세요. */
data class Outfit(
    val id: Long,
    val imageUrl: String,
    val tags: List<String>,
    val displayOrder: Int,
)

data class OutfitSet(
    val outfits: List<Outfit>,
    /** 서버 `level_labels`. 없으면 비어 있어요. */
    val levelLabels: Map<Int, String>,
)

interface OnboardingData {
    /** `GET /onboarding/outfits` */
    suspend fun fetchOutfits(): OutfitSet

    /** `PUT /onboarding/ratings`. 돌려주는 값은 `mean_offset`이에요. */
    suspend fun submitRatings(scores: Map<Long, Int>): Double?
}

/** 서버 문구가 없는 레벨에 쓰는 기본 문구. */
val DEFAULT_LEVEL_LABELS: Map<Int, String> = mapOf(
    1 to "집 앞 편의점",
    2 to "가벼운 외출",
    3 to "꽤 신경 쓴 외출",
    4 to "힘 준 외출",
    5 to "꾸꾸꾸꾸꾸",
)

/**
 * 02-0, 02, 02-9가 같이 쓰는 값. 앱에 하나만 만들어요.
 * [meanOffset]은 계정마다 다르니 로그아웃·401 정리 단계에서 [clear]를 불러요 (#190).
 */
class OnboardingStore(private val data: OnboardingData) {
    private val mutex = Mutex()
    private var cached: OutfitSet? = null

    var meanOffset: Double? = null
        private set

    /** 02-0에서 미리 부르고 02에서 그대로 써요. 실패한 결과는 남기지 않아요. */
    suspend fun outfits(): OutfitSet =
        mutex.withLock {
            cached ?: data.fetchOutfits().let { set ->
                require(set.outfits.isNotEmpty()) { "no reference outfits" }
                set.copy(
                    outfits = set.outfits.sortedBy { it.displayOrder },
                    levelLabels = DEFAULT_LEVEL_LABELS + set.levelLabels,
                ).also { cached = it }
            }
        }

    suspend fun submit(scores: Map<Long, Int>) {
        meanOffset = data.submitRatings(scores)
    }

    fun clear() {
        cached = null
        meanOffset = null
    }
}
