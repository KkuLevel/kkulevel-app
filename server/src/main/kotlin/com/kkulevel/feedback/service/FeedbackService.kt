package com.kkulevel.feedback.service

import com.kkulevel.appointment.dto.PastAppointment
import com.kkulevel.appointment.service.AppointmentService
import com.kkulevel.common.error.ApiException
import com.kkulevel.common.error.ErrorCode
import com.kkulevel.feedback.domain.AppointmentFeedback
import com.kkulevel.feedback.domain.AppointmentFeedbackRepository
import com.kkulevel.feedback.domain.FeedbackAnswer
import com.kkulevel.feedback.dto.FeedbackResponse
import com.kkulevel.feedback.dto.PendingFeedbackResponse
import com.kkulevel.scale.service.ScaleService
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.OffsetDateTime

/**
 * 약속 후 피드백 (07-B, 03 홈 배너).
 *
 * 피드백을 남길 수 있는 약속은 `AppointmentService.findPastAppointments`에 나오는 약속이에요.
 * 내가 참여 중이고, 결과가 나왔고(`resulted`·`done`), 시작 시각이 지난 약속이에요 (#20).
 * 같은 약속의 피드백이 두 번 반영되지 않게 막는 일은 feedback이 맡아요 (#18).
 */
@Service
@Transactional(readOnly = true)
class FeedbackService(
    private val feedbackRepository: AppointmentFeedbackRepository,
    private val appointmentService: AppointmentService,
    private val scaleService: ScaleService,
) {
    /**
     * 피드백을 저장하고 `ScaleService.applyFeedback`으로 내 피드백 보정값에 반영해요 (F-4).
     * `applyFeedback`은 이 트랜잭션에 합류해요. 반영이 실패하면 피드백 저장도 롤백되고, 그 예외가 그대로 나가요.
     *
     * @throws ApiException `FEEDBACK_NOT_ALLOWED`(403). 피드백을 남길 수 없는 약속일 때 (남의 약속, 결과 전, 시작 전, 없는 약속).
     * @throws ApiException `FEEDBACK_ALREADY_SUBMITTED`(409). 이 약속에 이미 피드백을 남겼을 때.
     * @throws ApiException `SCALE_NOT_FOUND`(404). 내 스케일이 없을 때 (`applyFeedback`이 던져요). 피드백은 남지 않아요.
     */
    @Transactional
    fun submit(
        userId: Long,
        appointmentId: Long,
        answer: FeedbackAnswer,
    ): FeedbackResponse {
        if (appointmentService.findPastAppointments(userId).none { it.appointmentId == appointmentId }) {
            throw ApiException(ErrorCode.FEEDBACK_NOT_ALLOWED, "user $userId cannot leave feedback on appointment $appointmentId")
        }
        if (feedbackRepository.existsByAppointmentIdAndUserId(appointmentId, userId)) {
            throw alreadySubmitted(userId, appointmentId)
        }

        val feedback =
            try {
                // 동시에 두 번 보내면 둘 다 위 확인을 지나요. 이때는 UQ 위반을 409로 바꿔요.
                // 보정을 부르기 전에 위반을 알아야 해서 바로 flush해요
                feedbackRepository.saveAndFlush(
                    AppointmentFeedback(
                        appointmentId = appointmentId,
                        userId = userId,
                        answer = answer,
                        createdAt = OffsetDateTime.now(),
                    ),
                )
            } catch (e: DataIntegrityViolationException) {
                throw alreadySubmitted(userId, appointmentId)
            }

        scaleService.applyFeedback(userId, appointmentId, answer.toScaleAnswer())
        return FeedbackResponse.from(feedback)
    }

    /** 피드백을 남길 수 있는 약속 중 아직 남기지 않은 약속을 최근 순으로 돌려줘요. */
    fun findPending(userId: Long): List<PendingFeedbackResponse> {
        val past = appointmentService.findPastAppointments(userId)
        if (past.isEmpty()) return emptyList()

        val submitted =
            feedbackRepository
                .findAppointmentIdsByUserIdAndAppointmentIdIn(userId, past.map { it.appointmentId })
                .toSet()
        return past.filterNot { it.appointmentId in submitted }.map(::toPending)
    }

    private fun toPending(past: PastAppointment) =
        PendingFeedbackResponse(
            appointmentId = past.appointmentId,
            title = past.title,
            startsAt = past.startsAt,
            status = past.status.value,
            myLevel = past.myLevel,
            otherNicknames = past.otherNicknames,
        )

    private fun alreadySubmitted(
        userId: Long,
        appointmentId: Long,
    ) = ApiException(ErrorCode.FEEDBACK_ALREADY_SUBMITTED, "user $userId already left feedback on appointment $appointmentId")
}
