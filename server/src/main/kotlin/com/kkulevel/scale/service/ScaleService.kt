package com.kkulevel.scale.service

import com.kkulevel.common.error.ApiException
import com.kkulevel.common.error.ErrorCode
import com.kkulevel.scale.domain.CommonLevelCalculator
import com.kkulevel.scale.domain.FeedbackAnswer
import com.kkulevel.scale.domain.ScaleFitter
import com.kkulevel.scale.domain.UserScale
import com.kkulevel.scale.domain.UserScaleRepository
import com.kkulevel.scale.dto.CommonLevelParticipant
import com.kkulevel.scale.dto.CommonLevelResult
import com.kkulevel.scale.dto.FeedbackResult
import com.kkulevel.scale.dto.ParticipantResultLevel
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
     * 참여자의 선택 레벨로 공통 레벨과 참여자별 결과 레벨을 계산해요 (C-3~C-5). DB에는 쓰지 않아요 (C-7).
     * `appointment`가 참여자 전원이 제출했을 때 호출하고, 결과는 `appointment`가 저장해요 (internal-api §2).
     *
     * @throws ApiException `SCALE_NOT_FOUND`(404). 스케일이 없는 참여자가 있을 때 (C-8).
     * @throws ApiException `INVALID_REQUEST`(400). 참여자가 없을 때.
     */
    fun computeCommonLevel(
        appointmentId: Long,
        participants: List<CommonLevelParticipant>,
    ): CommonLevelResult {
        if (participants.isEmpty()) {
            throw ApiException(ErrorCode.INVALID_REQUEST, "appointment $appointmentId has no participants")
        }
        val scales = userScaleRepository.findAllById(participants.map { it.userId }.toSet()).associateBy { it.userId }
        val inputs =
            participants.map {
                val scale = scales[it.userId] ?: throw ApiException(ErrorCode.SCALE_NOT_FOUND, "user ${it.userId} has no scale")
                scale to it.level
            }

        val result = CommonLevelCalculator.calculate(inputs)
        return CommonLevelResult(
            appointmentId = appointmentId,
            commonScore = result.commonScore,
            results = participants.zip(result.resultLevels) { p, level -> ParticipantResultLevel(p.userId, level) },
        )
    }

    /**
     * 약속 후 피드백을 내 피드백 보정값에 반영해요 (F-4, F-5). `feedback`이 피드백을 저장한 뒤 호출해요 (internal-api §4).
     * 같은 약속의 피드백이 두 번 반영되지 않게 막는 일은 `feedback`이 맡아요 (#18). `appointmentId`는 에러 메시지에만 써요.
     *
     * @throws ApiException `SCALE_NOT_FOUND`(404). 스케일이 없는 사용자일 때.
     */
    @Transactional
    fun applyFeedback(
        userId: Long,
        appointmentId: Long,
        answer: FeedbackAnswer,
    ): FeedbackResult {
        val scale =
            userScaleRepository.findByIdOrNull(userId)
                ?: throw ApiException(
                    ErrorCode.SCALE_NOT_FOUND,
                    "user $userId has no scale for feedback on appointment $appointmentId",
                )
        scale.applyFeedback(answer, OffsetDateTime.now())
        return FeedbackResult.from(scale)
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
