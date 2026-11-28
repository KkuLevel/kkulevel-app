package com.kkulevel.appointment.service

import com.kkulevel.appointment.domain.Appointment
import com.kkulevel.appointment.domain.AppointmentParticipant
import com.kkulevel.appointment.domain.AppointmentParticipantRepository
import com.kkulevel.appointment.domain.AppointmentRepository
import com.kkulevel.appointment.domain.AppointmentStatus
import com.kkulevel.appointment.domain.InviteCode
import com.kkulevel.appointment.domain.ParticipantStatus
import com.kkulevel.appointment.dto.AppointmentResponse
import com.kkulevel.appointment.dto.AppointmentSummaryResponse
import com.kkulevel.appointment.dto.CreateAppointmentRequest
import com.kkulevel.appointment.dto.FeedbackTarget
import com.kkulevel.appointment.dto.InvitePreviewResponse
import com.kkulevel.appointment.dto.ParticipantResponse
import com.kkulevel.appointment.dto.PastAppointment
import com.kkulevel.appointment.dto.UpdateAppointmentRequest
import com.kkulevel.common.error.ApiException
import com.kkulevel.common.error.ErrorCode
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.OffsetDateTime

/**
 * 약속 CRUD, 초대 코드 입장·거절, 레벨 제출 (03, 04, 04-B, 05, 05-B, 10).
 * feedback이 부르는 지난 약속 조회도 여기 있어요 (#20).
 *
 * 권한: 약속을 보거나 레벨을 내려면 참여 중(`joined`)이어야 하고, 수정·취소는 만든 사람만 해요 (A-3).
 * 비공개: 응답 DTO에는 내 선택 레벨만 담아요. 다른 참여자는 제출 여부만 내보내요 (A-8).
 */
@Service
@Transactional(readOnly = true)
class AppointmentService(
    private val appointmentRepository: AppointmentRepository,
    private val participantRepository: AppointmentParticipantRepository,
) {
    /** 약속을 만들고 만든 사람도 참여자로 넣어요. 초대 코드는 응답에 들어 있어요. */
    @Transactional
    fun create(
        userId: Long,
        request: CreateAppointmentRequest,
    ): AppointmentResponse {
        val now = OffsetDateTime.now()
        val appointment =
            appointmentRepository.save(
                Appointment(
                    creatorId = userId,
                    title = request.title.trim(),
                    startsAt = request.startsAt,
                    place = normalizePlace(request.place),
                    inviteCode = newInviteCode(),
                    createdAt = now,
                ),
            )
        participantRepository.save(AppointmentParticipant.joined(appointment.id, userId, now))
        return toResponse(appointment, userId)
    }

    /** 내가 참여 중인 약속을 시작 시각 순으로 돌려줘요. 취소된 약속과 거절한 약속은 빼요. */
    fun list(userId: Long): List<AppointmentSummaryResponse> {
        val mine = participantRepository.findAllByUserIdAndStatus(userId, ParticipantStatus.JOINED)
        if (mine.isEmpty()) return emptyList()

        val myByAppointment = mine.associateBy { it.appointmentId }
        val appointments =
            appointmentRepository.findAllByIdInAndStatusNotOrderByStartsAtAscIdAsc(
                myByAppointment.keys,
                AppointmentStatus.CANCELLED,
            )
        val counts =
            participantRepository
                .countAllByAppointmentIds(appointments.map { it.id }, ParticipantStatus.JOINED)
                .associateBy { it.appointmentId }

        return appointments.map {
            val count = counts[it.id]
            AppointmentSummaryResponse(
                id = it.id,
                title = it.title,
                startsAt = it.startsAt,
                place = it.place,
                status = it.status,
                createdByMe = it.isCreatedBy(userId),
                mySubmitted = myByAppointment.getValue(it.id).isSubmitted(),
                submittedCount = count?.submittedCount?.toInt() ?: 0,
                participantCount = count?.participantCount?.toInt() ?: 0,
            )
        }
    }

    fun get(
        userId: Long,
        appointmentId: Long,
    ): AppointmentResponse {
        val appointment = getAppointment(appointmentId)
        requireJoined(appointment, userId)
        return toResponse(appointment, userId)
    }

    /** 만든 사람만 이름·일시·장소를 고쳐요. 취소된 약속은 고칠 수 없어요. */
    @Transactional
    fun update(
        userId: Long,
        appointmentId: Long,
        request: UpdateAppointmentRequest,
    ): AppointmentResponse {
        val appointment = getCreatedBy(appointmentId, userId)
        if (appointment.isCancelled()) throw ApiException(ErrorCode.APPOINTMENT_ALREADY_CANCELLED)
        appointment.update(request.title.trim(), request.startsAt, normalizePlace(request.place))
        return toResponse(appointment, userId)
    }

    @Transactional
    fun cancel(
        userId: Long,
        appointmentId: Long,
    ) {
        val appointment = getCreatedBy(appointmentId, userId)
        if (appointment.isCancelled()) throw ApiException(ErrorCode.APPOINTMENT_ALREADY_CANCELLED)
        appointment.cancel()
    }

    /** 초대 코드로 약속을 미리 봐요 (04-B). 참여하기 전이라 누구나 볼 수 있고, 인원수만 알려 줘요. */
    fun getInvite(
        userId: Long,
        inviteCode: String,
    ): InvitePreviewResponse {
        val appointment = getByInviteCode(inviteCode)
        val me = participantRepository.findByAppointmentIdAndUserId(appointment.id, userId)
        return InvitePreviewResponse(
            id = appointment.id,
            title = appointment.title,
            startsAt = appointment.startsAt,
            place = appointment.place,
            status = appointment.status,
            participantCount = countJoined(appointment.id),
            myStatus = me?.status,
        )
    }

    /**
     * 초대 코드로 참여해요. 이미 참여 중이면 그대로 돌려주고, 거절했던 사람은 다시 참여해요.
     * 레벨을 입력받는 중인 약속에만 들어갈 수 있어요.
     */
    @Transactional
    fun join(
        userId: Long,
        inviteCode: String,
    ): AppointmentResponse {
        val appointment = getByInviteCode(inviteCode)
        val me = participantRepository.findByAppointmentIdAndUserId(appointment.id, userId)
        if (me?.isJoined() == true) return toResponse(appointment, userId)

        requireCollecting(appointment)
        val now = OffsetDateTime.now()
        if (me == null) {
            participantRepository.save(AppointmentParticipant.joined(appointment.id, userId, now))
        } else {
            me.join(now)
        }
        // TODO(api): 스케일이 없는 사용자를 막을지 #17 결론에 맞춰 추가
        return toResponse(appointment, userId)
    }

    /** 미리보기에서 거절해요 (04-B). 이미 참여 중인 사람(만든 사람 포함)은 거절할 수 없어요. */
    @Transactional
    fun decline(
        userId: Long,
        appointmentId: Long,
    ) {
        val appointment = getAppointment(appointmentId)
        requireCollecting(appointment)
        val me = participantRepository.findByAppointmentIdAndUserId(appointmentId, userId)
        when {
            me == null -> participantRepository.save(AppointmentParticipant.declined(appointmentId, userId, OffsetDateTime.now()))
            me.isJoined() -> throw ApiException(ErrorCode.APPOINTMENT_ALREADY_JOINED)
            else -> Unit // 이미 거절했어요
        }
    }

    /** 내 선택 레벨을 내거나 고쳐요 (05, 05-B). 결과가 나온 뒤에는 고칠 수 없어요 (A-7). */
    @Transactional
    fun submitLevel(
        userId: Long,
        appointmentId: Long,
        level: Int,
    ): AppointmentResponse {
        val appointment = getAppointment(appointmentId)
        val me = requireJoined(appointment, userId)
        requireCollecting(appointment)
        me.submit(level, OffsetDateTime.now())
        // TODO(api): 입력 완료 알림과, 참여 중인 전원이 제출했을 때 결과 계산 (#45 computeCommonLevel, #50 NotifyService.send 병합 후)
        return toResponse(appointment, userId)
    }

    /**
     * 내가 참여 중이고 시작 시각이 지난, 결과가 나온 약속(`resulted`·`done`)을 시작 시각이 최근인 순서로 돌려줘요.
     * feedback이 `GET /feedback/pending`(03 홈 배너, 07-B)에 써요 (#20). 피드백을 이미 남긴 약속은 feedback이 걸러요.
     *
     * 입력받는 중인 약속은 홈에서 입력·대기 카드로 보이고 보정 기준이 될 결과도 없어서 빼요. 취소된 약속도 빼요.
     * 내가 레벨을 내지 않은 약속은 들어 있고, 이때 `myLevel`은 null이에요.
     */
    fun findPastAppointments(userId: Long): List<PastAppointment> {
        val mine = participantRepository.findAllByUserIdAndStatus(userId, ParticipantStatus.JOINED)
        if (mine.isEmpty()) return emptyList()

        val myByAppointment = mine.associateBy { it.appointmentId }
        return appointmentRepository
            .findAllByIdInAndStatusInAndStartsAtBeforeOrderByStartsAtDescIdDesc(
                myByAppointment.keys,
                RESULTED_STATUSES,
                OffsetDateTime.now(),
            ).map {
                PastAppointment(
                    appointmentId = it.id,
                    title = it.title,
                    startsAt = it.startsAt,
                    status = it.status,
                    myLevel = myByAppointment.getValue(it.id).resultLevel,
                    // TODO(api): users 테이블이 생기면 UserService.findNicknames로 나를 뺀 참여자 닉네임을 채워요 (#20)
                    otherNicknames = emptyList(),
                )
            }
    }

    /**
     * 시작 시각이 [startedAfter]와 [startedBefore] 사이이고 결과가 나온 약속(`resulted`·`done`)과,
     * 그 약속에 참여 중인 사람 전원을 돌려줘요. feedback의 피드백 요청 스케줄러가 알림 보낼 대상을 찾을 때 써요 (#20).
     *
     * 두 시각은 feedback이 정하고, 여기서는 `startedAfter <= starts_at < startedBefore`로만 걸러요.
     * [startedAfter]가 [startedBefore]보다 늦거나 같으면 빈 목록이에요.
     * 이미 요청을 보낸 약속은 feedback이 notify에 물어 걸러요.
     */
    fun findFeedbackTargets(
        startedAfter: OffsetDateTime,
        startedBefore: OffsetDateTime,
    ): List<FeedbackTarget> {
        val appointments =
            appointmentRepository.findAllByStatusInAndStartsAtGreaterThanEqualAndStartsAtBeforeOrderByStartsAtAscIdAsc(
                RESULTED_STATUSES,
                startedAfter,
                startedBefore,
            )
        if (appointments.isEmpty()) return emptyList()

        val userIdsByAppointment =
            participantRepository
                .findAllByAppointmentIdInAndStatus(appointments.map { it.id }, ParticipantStatus.JOINED)
                .groupBy({ it.appointmentId }, { it.userId })
        return appointments.map {
            FeedbackTarget(
                appointmentId = it.id,
                title = it.title,
                userIds = userIdsByAppointment[it.id].orEmpty(),
            )
        }
    }

    private fun toResponse(
        appointment: Appointment,
        userId: Long,
    ): AppointmentResponse {
        val joined =
            participantRepository.findAllByAppointmentIdAndStatusOrderByJoinedAtAscIdAsc(
                appointment.id,
                ParticipantStatus.JOINED,
            )
        val me = joined.firstOrNull { it.userId == userId }
        return AppointmentResponse(
            id = appointment.id,
            title = appointment.title,
            startsAt = appointment.startsAt,
            place = appointment.place,
            status = appointment.status,
            inviteCode = appointment.inviteCode,
            createdByMe = appointment.isCreatedBy(userId),
            myLevel = me?.selectedLevel,
            submittedCount = joined.count { it.isSubmitted() },
            participantCount = joined.size,
            participants =
                joined.map {
                    ParticipantResponse(
                        isMe = it.userId == userId,
                        isCreator = appointment.isCreatedBy(it.userId),
                        submitted = it.isSubmitted(),
                    )
                },
        )
    }

    private fun getAppointment(appointmentId: Long): Appointment =
        appointmentRepository.findByIdOrNull(appointmentId)
            ?: throw ApiException(ErrorCode.APPOINTMENT_NOT_FOUND, "appointment $appointmentId not found")

    private fun getByInviteCode(inviteCode: String): Appointment =
        appointmentRepository.findByInviteCode(InviteCode.normalize(inviteCode))
            ?: throw ApiException(ErrorCode.INVITE_CODE_NOT_FOUND)

    private fun getCreatedBy(
        appointmentId: Long,
        userId: Long,
    ): Appointment {
        val appointment = getAppointment(appointmentId)
        if (!appointment.isCreatedBy(userId)) {
            throw ApiException(ErrorCode.APPOINTMENT_FORBIDDEN, "only the creator can change appointment $appointmentId")
        }
        return appointment
    }

    private fun requireJoined(
        appointment: Appointment,
        userId: Long,
    ): AppointmentParticipant =
        participantRepository
            .findByAppointmentIdAndUserId(appointment.id, userId)
            ?.takeIf { it.isJoined() }
            ?: throw ApiException(ErrorCode.APPOINTMENT_FORBIDDEN, "not a participant of appointment ${appointment.id}")

    private fun requireCollecting(appointment: Appointment) {
        if (!appointment.isCollecting()) {
            throw ApiException(ErrorCode.APPOINTMENT_NOT_COLLECTING, "appointment ${appointment.id} is ${appointment.status.value}")
        }
    }

    private fun countJoined(appointmentId: Long): Int =
        participantRepository.countByAppointmentIdAndStatus(appointmentId, ParticipantStatus.JOINED).toInt()

    /** 겹치지 않는 코드를 찾을 때까지 다시 만들어요. 10억 가지 중이라 몇 번 안에 끝나요. */
    private fun newInviteCode(): String =
        generateSequence { InviteCode.generate() }
            .take(INVITE_CODE_ATTEMPTS)
            .firstOrNull { !appointmentRepository.existsByInviteCode(it) }
            ?: throw IllegalStateException("could not generate a unique invite code")

    private fun normalizePlace(place: String?): String? = place?.trim()?.ifEmpty { null }

    companion object {
        private const val INVITE_CODE_ATTEMPTS = 10

        /** 결과가 나온 약속. 피드백 대상이에요 */
        private val RESULTED_STATUSES = listOf(AppointmentStatus.RESULTED, AppointmentStatus.DONE)
    }
}
