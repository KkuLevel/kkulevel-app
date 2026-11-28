package com.kkulevel.scale.service

import com.kkulevel.common.error.ApiException
import com.kkulevel.common.error.ErrorCode
import com.kkulevel.scale.domain.FeedbackAnswer
import com.kkulevel.scale.domain.UserScaleRepository
import com.kkulevel.scale.dto.CommonLevelParticipant
import com.kkulevel.scale.dto.ParticipantResultLevel
import com.kkulevel.scale.dto.ScaleFitPair
import com.kkulevel.support.IntegrationTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.data.repository.findByIdOrNull
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** 마이그레이션으로 만든 `user_scales`에 실제로 저장되는지 PostgreSQL로 확인해요. */
@IntegrationTest
class ScaleServiceTest(
    @Autowired private val scaleService: ScaleService,
    @Autowired private val userScaleRepository: UserScaleRepository,
) {
    @BeforeEach
    fun clean() {
        userScaleRepository.deleteAll()
    }

    /** 기준 레벨 1~5에 한 장씩, 정책서 §7 계산 예시 1과 같은 구성이에요. */
    private fun pairs(vararg scores: Int) =
        scores.mapIndexed { i, score -> ScaleFitPair(outfitId = i + 1L, refLevel = i + 1, score = score) }

    private fun assertStored(
        userId: Long,
        expectedA: Double,
        expectedB: Double,
    ) {
        val stored = assertNotNull(userScaleRepository.findByIdOrNull(userId))
        assertEquals(expectedA, stored.a, 1e-9)
        assertEquals(expectedB, stored.b, 1e-9)
        assertEquals(0.0, stored.feedbackOffset)
    }

    @Test
    fun `계산 예시 1의 세 사용자의 스케일이 저장된다`() {
        scaleService.fit(1, pairs(1, 2, 3, 4, 5))
        scaleService.fit(2, pairs(1, 1, 2, 3, 4))
        scaleService.fit(3, pairs(2, 3, 4, 5, 5))

        assertStored(1, 1.0, 0.0)
        assertStored(2, 13.0 / 15, -0.4)
        assertStored(3, 13.0 / 15, 1.2)
    }

    @Test
    fun `결과에 저장한 값과 user_id가 들어 있다`() {
        val result = scaleService.fit(42, pairs(1, 1, 2, 3, 4))

        assertEquals(42, result.userId)
        assertEquals(13.0 / 15, result.a, 1e-9)
        assertEquals(-0.4, result.b, 1e-9)
        assertEquals(0.0, result.feedbackOffset)
    }

    @Test
    fun `이미 스케일이 있으면 덮어쓰고 피드백 보정값은 0으로 되돌린다`() {
        scaleService.fit(1, pairs(1, 2, 3, 4, 5))
        // 피드백이 쌓여 있던 상태로 만들어요
        userScaleRepository.save(assertNotNull(userScaleRepository.findByIdOrNull(1)).apply { feedbackOffset = 0.6 })

        scaleService.fit(1, pairs(2, 3, 4, 5, 5))

        // assertStored가 feedback_offset이 0인지도 확인해요
        assertStored(1, 13.0 / 15, 1.2)
        assertEquals(1, userScaleRepository.count())
    }

    @Test
    fun `a가 0·3보다 작으면 SCALE_NOT_FITTABLE을 던진다`() {
        val e = assertFailsWith<ApiException> { scaleService.fit(1, pairs(5, 4, 3, 2, 1)) }

        assertEquals(ErrorCode.SCALE_NOT_FITTABLE, e.errorCode)
        assertEquals("slope is below 0.3", e.message)
    }

    @Test
    fun `내 점수가 전부 같으면 SCALE_NOT_FITTABLE을 던지고 기존 스케일은 그대로다`() {
        scaleService.fit(1, pairs(1, 1, 2, 3, 4))

        val e = assertFailsWith<ApiException> { scaleService.fit(1, pairs(3, 3, 3, 3, 3)) }

        assertEquals(ErrorCode.SCALE_NOT_FITTABLE, e.errorCode)
        assertEquals(422, e.errorCode.status.value())
        assertEquals("all scores are identical", e.message)
        assertStored(1, 13.0 / 15, -0.4)
    }

    @Test
    fun `스케일이 없는 사용자가 학습에 실패하면 스케일이 생기지 않는다`() {
        assertFailsWith<ApiException> { scaleService.fit(1, pairs(4, 4, 4, 4, 4)) }

        assertEquals(0, userScaleRepository.count())
    }

    @Test
    fun `저장된 스케일로 계산 예시 1의 공통 레벨과 결과 레벨을 돌려준다`() {
        scaleService.fit(1, pairs(1, 2, 3, 4, 5))
        scaleService.fit(2, pairs(1, 1, 2, 3, 4))
        scaleService.fit(3, pairs(2, 3, 4, 5, 5))

        val result =
            scaleService.computeCommonLevel(
                appointmentId = 7,
                participants = listOf(3L, 1L, 2L).map { CommonLevelParticipant(userId = it, level = 3) },
            )

        assertEquals(7, result.appointmentId)
        assertEquals(3.0, result.commonScore, 1e-9)
        // 입력 순서(다, 가, 나) 그대로 돌려줘요
        assertEquals(
            listOf(ParticipantResultLevel(3, 4), ParticipantResultLevel(1, 3), ParticipantResultLevel(2, 2)),
            result.results,
        )
    }

    @Test
    fun `스케일이 없는 참여자가 있으면 SCALE_NOT_FOUND를 던진다`() {
        scaleService.fit(1, pairs(1, 2, 3, 4, 5))

        val e =
            assertFailsWith<ApiException> {
                scaleService.computeCommonLevel(7, listOf(CommonLevelParticipant(1, 3), CommonLevelParticipant(63, 4)))
            }

        assertEquals(ErrorCode.SCALE_NOT_FOUND, e.errorCode)
        assertEquals(404, e.errorCode.status.value())
        assertEquals("user 63 has no scale", e.message)
    }

    @Test
    fun `참여자가 없으면 INVALID_REQUEST를 던진다`() {
        val e = assertFailsWith<ApiException> { scaleService.computeCommonLevel(7, emptyList()) }

        assertEquals(ErrorCode.INVALID_REQUEST, e.errorCode)
    }

    @Test
    fun `피드백을 반영하면 피드백 보정값만 바뀌고 a와 b는 그대로다`() {
        scaleService.fit(1, pairs(1, 1, 2, 3, 4))

        val result = scaleService.applyFeedback(1, 7, FeedbackAnswer.MORE)

        assertEquals(1, result.userId)
        assertEquals(0.2, result.feedbackOffset)
        val stored = assertNotNull(userScaleRepository.findByIdOrNull(1))
        assertEquals(0.2, stored.feedbackOffset)
        assertEquals(13.0 / 15, stored.a, 1e-9)
        assertEquals(-0.4, stored.b, 1e-9)
    }

    @Test
    fun `피드백 보정값은 공통 레벨 계산에 들어간다`() {
        scaleService.fit(1, pairs(1, 2, 3, 4, 5))
        repeat(3) { scaleService.applyFeedback(1, it.toLong(), FeedbackAnswer.MORE) }

        // x = (3 − 0 − 0.6) / 1.0 = 2.4, 결과 레벨 = round(2.4 + 0.6) = 3
        val result = scaleService.computeCommonLevel(7, listOf(CommonLevelParticipant(1, 3)))

        assertEquals(2.4, result.commonScore, 1e-9)
        assertEquals(3, result.results.single().resultLevel)
    }

    @Test
    fun `스케일이 없는 사용자의 피드백은 SCALE_NOT_FOUND를 던진다`() {
        val e = assertFailsWith<ApiException> { scaleService.applyFeedback(63, 7, FeedbackAnswer.LESS) }

        assertEquals(ErrorCode.SCALE_NOT_FOUND, e.errorCode)
    }

    @Test
    fun `기준 착장 평가로 스케일이 생긴 사용자만 hasScale이 true다`() {
        scaleService.fit(1, pairs(1, 2, 3, 4, 5))

        assertTrue(scaleService.hasScale(1))
        assertFalse(scaleService.hasScale(2))
    }

    @Test
    fun `학습에 실패한 사용자는 hasScale이 false다`() {
        assertFailsWith<ApiException> { scaleService.fit(1, pairs(3, 3, 3, 3, 3)) }

        assertFalse(scaleService.hasScale(1))
    }
}
