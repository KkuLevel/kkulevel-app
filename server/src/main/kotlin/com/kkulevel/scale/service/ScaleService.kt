package com.kkulevel.scale.service

import com.kkulevel.common.error.ApiException
import com.kkulevel.common.error.ErrorCode
import com.kkulevel.scale.domain.ScaleFitter
import com.kkulevel.scale.domain.UserScale
import com.kkulevel.scale.domain.UserScaleRepository
import com.kkulevel.scale.dto.ScaleFitPair
import com.kkulevel.scale.dto.UserScaleResult
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.OffsetDateTime

@Service
@Transactional(readOnly = true)
class ScaleService(
    private val userScaleRepository: UserScaleRepository,
) {
    /**
     * 기준 착장 평가로 내 스케일을 학습해 저장해요. 이미 있으면 a, b를 덮어써요 (S-6, S-7).
     * `onboarding`이 평가를 저장한 직후 호출해요 (internal-api §1).
     *
     * @throws ApiException `SCALE_NOT_FITTABLE`(422). 내 점수가 전부 같을 때. 이때 기존 스케일은 바뀌지 않아요.
     */
    @Transactional
    fun fit(
        userId: Long,
        pairs: List<ScaleFitPair>,
    ): UserScaleResult {
        val line =
            ScaleFitter.fit(pairs.map { it.refLevel to it.score })
                ?: throw ApiException(ErrorCode.SCALE_NOT_FITTABLE, notFittableMessage(pairs))

        val now = OffsetDateTime.now()
        val scale =
            userScaleRepository.findByIdOrNull(userId)?.apply { refit(line.a, line.b, now) }
                ?: userScaleRepository.save(UserScale(userId = userId, a = line.a, b = line.b, updatedAt = now))
        return UserScaleResult.from(scale)
    }

    /**
     * 내 스케일이 있는지 알려 줘요. 기준 착장 평가를 마친 사용자만 true예요.
     * `appointment`가 약속 생성과 입장에서 스케일이 없는 사용자를 막을 때 호출해요 (#17).
     */
    fun hasScale(userId: Long): Boolean = userScaleRepository.existsById(userId)

    private fun notFittableMessage(pairs: List<ScaleFitPair>): String =
        when {
            pairs.size < 2 -> "at least 2 ratings are required"
            pairs.map { it.score }.distinct().size == 1 -> "all scores are identical"
            pairs.map { it.refLevel }.distinct().size == 1 -> "all reference levels are identical"
            else -> "slope is below ${ScaleFitter.MIN_A}"
        }
}
