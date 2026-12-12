package com.kkulevel.appointment.service

import com.kkulevel.appointment.domain.Appointment
import com.kkulevel.appointment.domain.AppointmentParticipant
import com.kkulevel.appointment.domain.AppointmentParticipantRepository
import com.kkulevel.appointment.domain.AppointmentRepository
import com.kkulevel.appointment.domain.AppointmentStatus
import com.kkulevel.appointment.domain.InviteCode
import com.kkulevel.appointment.domain.ParticipantStatus
import com.kkulevel.appointment.dto.AppointmentResponse
import com.kkulevel.appointment.dto.AppointmentResultResponse
import com.kkulevel.appointment.dto.AppointmentSummaryResponse
import com.kkulevel.appointment.dto.CreateAppointmentRequest
import com.kkulevel.appointment.dto.FeedbackTarget
import com.kkulevel.appointment.dto.InvitePreviewResponse
import com.kkulevel.appointment.dto.ParticipantResponse
import com.kkulevel.appointment.dto.PastAppointment
import com.kkulevel.appointment.dto.UpdateAppointmentRequest
import com.kkulevel.auth.service.UserService
import com.kkulevel.common.error.ApiException
import com.kkulevel.common.error.ErrorCode
import com.kkulevel.notify.dto.NotificationContent
import com.kkulevel.notify.service.NotifyService
import com.kkulevel.scale.dto.CommonLevelParticipant
import com.kkulevel.scale.service.ScaleService
import org.slf4j.LoggerFactory
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.OffsetDateTime

/**
 * 약속 CRUD, 초대 코드 입장·거절, 레벨 제출과 결과 (03, 04, 04-B, 05, 05-B, 06, 10).
 * feedback이 부르는 지난 약속 조회도 여기 있어요 (#20).
 *
 * 권한: 약속을 보거나 레벨을 내려면 참여 중(`joined`)이어야 하고, 수정·취소는 만든 사람만 해요 (A-3).
 * 비공개: 응답 DTO에는 내 선택 레벨과 내 결과 레벨만 담아요. 다른 참여자는 제출 여부만 내보내요 (A-8, A-9).
 */
@Service
@Transactional(readOnly = true)
class AppointmentService(
    private val appointmentRepository: AppointmentRepository,
    private val participantRepository: AppointmentParticipantRepository,
    private val scaleService: ScaleService,
    private val notifyService: NotifyService,
    private val userService: UserService,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    /**
     * 약속을 만들고 만든 사람도 참여자로 넣어요. 초대 코드는 응답에 들어 있어요.
     * 스케일이 없으면 409 `SCALE_REQUIRED`예요 (#17 제안).
     */
    @Transactional
    fun create(
        userId: Long,
        request: CreateAppointmentRequest,
    ): AppointmentResponse {
        requireScale(userId)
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
     * 레벨을 입력받는 중인 약속에만 들어갈 수 있고, 스케일이 없으면 409 `SCALE_REQUIRED`예요 (#17 제안).
     */
    @Transactional
    fun join(
        userId: Long,
        inviteCode: String,
    ): AppointmentResponse {
        val appointment = getByInviteCodeForUpdate(inviteCode)
        val me = participantRepository.findByAppointmentIdAndUserId(appointment.id, userId)
        if (me?.isJoined() == true) return toResponse(appointment, userId)

        requireCollecting(appointment)
        requireScale(userId)
        val now = OffsetDateTime.now()
        if (me == null) {
            participantRepository.save(AppointmentParticipant.joined(appointment.id, userId, now))
        } else {
            me.join(now)
        }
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

    /**
     * 내 선택 레벨을 내거나 고쳐요 (05, 05-B). 결과가 나온 뒤에는 고칠 수 없어요 (A-7).
     *
     * 참여 중인 사람이 2명 이상이고 전원이 냈으면 바로 결과를 계산해요 (C-1, #17). 응답의 `status`가 `resulted`로 와요.
     * 결과가 나오지 않았고 처음 낸 거면 다른 참여자에게 입력 알림을 보내요. 레벨을 고칠 때는 보내지 않아요.
     *
     * 마지막 두 사람이 동시에 내면 서로 상대가 아직 안 낸 걸로 보고 아무도 계산하지 않을 수 있어요.
     * 그래서 약속 행을 잠가 같은 약속의 제출을 하나씩 처리해요.
     */
    @Transactional
    fun submitLevel(
        userId: Long,
        appointmentId: Long,
        level: Int,
    ): AppointmentResponse {
        val appointment = getAppointmentForUpdate(appointmentId)
        val me = requireJoined(appointment, userId)
        requireCollecting(appointment)
        val firstSubmission = !me.isSubmitted()
        val now = OffsetDateTime.now()
        me.submit(level, now)

        val joined = findJoined(appointment.id)
        val everyoneSubmitted = joined.size >= MIN_RESULT_PARTICIPANTS && joined.all { it.isSubmitted() }
        val resulted = everyoneSubmitted && calculateResult(appointment, joined, now)
        if (firstSubmission && !resulted) {
            notifyService.send(
                joined.map { it.userId }.filter { it != userId },
                appointment.id,
                NotificationContent.Submitted(appointment.title, joined.count { it.isSubmitted() }, joined.size),
            )
        }
        return toResponse(appointment, userId, joined)
    }

    /**
     * 만든 사람이 제출한 사람만으로 결과를 내요 (10, C-2, #36). 응답의 `status`가 `resulted`로 와요.
     * 제출하지 않은 사람은 결과 레벨 없이 끝나고 이후에는 제출할 수 없어요 (A-7). 결과 알림은 이 사람들에게도 가요.
     *
     * 제출한 사람이 2명보다 적으면 409예요 (#17 제안). 스케일이 없는 제출자가 있으면 `SCALE_NOT_FOUND`이고 약속은 그대로예요.
     */
    @Transactional
    fun close(
        userId: Long,
        appointmentId: Long,
    ): AppointmentResponse {
        val appointment = getCreatedBy(appointmentId, userId)
        requireCollecting(appointment)
        val joined = findJoined(appointment.id)
        val submittedCount = joined.count { it.isSubmitted() }
        if (submittedCount < MIN_RESULT_PARTICIPANTS) {
            throw ApiException(
                ErrorCode.APPOINTMENT_TOO_FEW_SUBMISSIONS,
                "$submittedCount submitted, at least $MIN_RESULT_PARTICIPANTS required",
            )
        }
        if (!calculateResult(appointment, joined, OffsetDateTime.now())) {
            throw ApiException(ErrorCode.SCALE_NOT_FOUND, "a participant of appointment $appointmentId has no scale")
        }
        return toResponse(appointment, userId, joined)
    }

    /** 내 결과 레벨과 결과 계산에 들어간 인원이에요 (06). 다른 참여자의 결과 레벨은 담지 않아요 (A-9). */
    fun getResult(
        userId: Long,
        appointmentId: Long,
    ): AppointmentResultResponse {
        val appointment = getAppointment(appointmentId)
        val me = requireJoined(appointment, userId)
        if (!appointment.isResulted()) {
            throw ApiException(ErrorCode.APPOINTMENT_NOT_RESULTED, "appointment $appointmentId is ${appointment.status.value}")
        }
        return AppointmentResultResponse(
            resultLevel = me.resultLevel,
            participantCount = findJoined(appointment.id).count { it.resultLevel != null },
        )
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
        val appointments =
            appointmentRepository.findAllByIdInAndStatusInAndStartsAtBeforeOrderByStartsAtDescIdDesc(
                myByAppointment.keys,
                RESULTED_STATUSES,
                OffsetDateTime.now(),
            )
        if (appointments.isEmpty()) return emptyList()

        // 나를 뺀 참여자를 약속마다 참여한 순서로 모아 두고, 닉네임은 한 번에 받아요 (#162)
        val othersByAppointment =
            participantRepository
                .findAllByAppointmentIdInAndStatus(appointments.map { it.id }, ParticipantStatus.JOINED)
                .filter { it.userId != userId }
                .sortedWith(compareBy({ it.joinedAt }, { it.id }))
                .groupBy { it.appointmentId }
        val nicknames = userService.findNicknames(othersByAppointment.values.flatten().map { it.userId })
        return appointments.map {
            PastAppointment(
                appointmentId = it.id,
                title = it.title,
                startsAt = it.startsAt,
                status = it.status,
                myLevel = myByAppointment.getValue(it.id).resultLevel,
                otherNicknames = othersByAppointment[it.id].orEmpty().mapNotNull { other -> nicknames[other.userId] },
            )
        }
    }

    /**
     * [userId]와 [otherUserIds]의 각 사람이 함께 참여한(`joined`) 약속 수예요. 취소된 약속은 세지 않아요 (정책서 F-7).
     * friend가 `GET /friends`의 `appointment_count`에 써요 (internal-api §8).
     * 함께한 약속이 없는 사람은 결과에 없어요. 빈 입력이면 빈 Map이에요.
     */
    fun countSharedAppointments(
        userId: Long,
        otherUserIds: Collection<Long>,
    ): Map<Long, Int> {
        if (otherUserIds.isEmpty()) return emptyMap()
        return participantRepository
            .countSharedAppointments(userId, otherUserIds.toSet(), ParticipantStatus.JOINED, AppointmentStatus.CANCELLED)
            .associate { it.userId to it.count.toInt() }
    }

    /**
     * 결과가 나온 약속(`resulted`·`done`) 중 **시작 시각과 결과가 나온 시각 중 늦은 쪽**이 [startedAfter]와 [startedBefore] 사이인 약속과,
     * 그 약속에 참여 중인 사람 전원을 돌려줘요. feedback의 피드백 요청 스케줄러가 알림 보낼 대상을 찾을 때 써요 (#20).
     *
     * 두 시각은 feedback이 정하고, 여기서는 `startedAfter <= max(starts_at, resulted_at) < startedBefore`로만 걸러요.
     * 보통은 결과가 약속 전에 나와서 시작 시각으로 걸러져요. 만든 사람이 약속이 지나고 며칠 뒤 결과를 내면(C-2, #36)
     * 결과가 나온 시각으로 걸러져서, 요청이 빠지지 않고 결과가 나온 다음 날 보내져요 (#99).
     * [startedAfter]가 [startedBefore]보다 늦거나 같으면 빈 목록이에요.
     * 이미 요청을 보낸 약속은 feedback이 notify에 물어 걸러요.
     */
    fun findFeedbackTargets(
        startedAfter: OffsetDateTime,
        startedBefore: OffsetDateTime,
    ): List<FeedbackTarget> {
        val appointments =
            appointmentRepository.findFeedbackTargets(RESULTED_STATUSES, startedAfter, startedBefore)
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

    /**
     * [joined] 중 레벨을 낸 사람의 선택 레벨로 결과를 계산해 저장하고, [joined] 전원에게 결과 알림을 보내요 (C-3~C-7).
     * 내지 않은 사람은 결과 레벨 없이 남아요. 만든 사람이 결과를 낼 때(C-2, #36)도 이 메서드를 써요.
     *
     * 스케일이 없는 참여자가 있으면 계산하지 않고 false를 돌려줘요. 제출은 그대로 저장되고 약속은 `collecting`으로 남아요 (#17).
     * `computeCommonLevel`이 `SCALE_NOT_FOUND`를 던지게 두면, 잡더라도 이 트랜잭션이 rollback-only가 돼서 제출까지 취소돼요.
     * 그래서 먼저 확인해요.
     */
    private fun calculateResult(
        appointment: Appointment,
        joined: List<AppointmentParticipant>,
        now: OffsetDateTime,
    ): Boolean {
        val submitted = joined.filter { it.isSubmitted() }
        val withoutScale = submitted.map { it.userId }.filterNot { scaleService.hasScale(it) }
        if (withoutScale.isNotEmpty()) {
            log.warn("Result of appointment {} is not calculated: users {} have no scale", appointment.id, withoutScale)
            return false
        }

        val result =
            scaleService.computeCommonLevel(
                appointment.id,
                submitted.map { CommonLevelParticipant(it.userId, checkNotNull(it.selectedLevel)) },
            )
        val levels = result.results.associate { it.userId to it.resultLevel }
        submitted.forEach { it.applyResultLevel(levels.getValue(it.userId)) }
        appointment.markResulted(result.commonScore, now)
        notifyService.send(joined.map { it.userId }, appointment.id, NotificationContent.Result(appointment.title))
        return true
    }

    private fun toResponse(
        appointment: Appointment,
        userId: Long,
        joined: List<AppointmentParticipant> = findJoined(appointment.id),
    ): AppointmentResponse {
        val me = joined.firstOrNull { it.userId == userId }
        val nicknames = userService.findNicknames(joined.map { it.userId })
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
                        nickname = nicknames[it.userId],
                    )
                },
        )
    }

    private fun getAppointment(appointmentId: Long): Appointment =
        appointmentRepository.findByIdOrNull(appointmentId)
            ?: throw ApiException(ErrorCode.APPOINTMENT_NOT_FOUND, "appointment $appointmentId not found")

    private fun getAppointmentForUpdate(appointmentId: Long): Appointment =
        appointmentRepository.findByIdForUpdate(appointmentId)
            ?: throw ApiException(ErrorCode.APPOINTMENT_NOT_FOUND, "appointment $appointmentId not found")

    /** 참여 중인 사람을 참여한 순서로 */
    private fun findJoined(appointmentId: Long): List<AppointmentParticipant> =
        participantRepository.findAllByAppointmentIdAndStatusOrderByJoinedAtAscIdAsc(appointmentId, ParticipantStatus.JOINED)

    private fun getByInviteCode(inviteCode: String): Appointment =
        appointmentRepository.findByInviteCode(InviteCode.normalize(inviteCode))
            ?: throw ApiException(ErrorCode.INVITE_CODE_NOT_FOUND)

    private fun getByInviteCodeForUpdate(inviteCode: String): Appointment =
        appointmentRepository.findByInviteCodeForUpdate(InviteCode.normalize(inviteCode))
            ?: throw ApiException(ErrorCode.INVITE_CODE_NOT_FOUND)

    /** 수정·취소에서 써요. 행을 잠가서 결과 계산과 겹치지 않게 해요 */
    private fun getCreatedBy(
        appointmentId: Long,
        userId: Long,
    ): Appointment {
        val appointment = getAppointmentForUpdate(appointmentId)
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

    /**
     * 기준 착장 평가로 스케일이 생긴 사용자만 약속을 만들거나 새로 들어와요 (#17 제안).
     * 스케일이 없는 참여자가 레벨을 내면 결과 계산이 실패해요 (C-8). 앱은 이 코드를 받으면 온보딩(02-0)으로 보내요.
     * 스케일은 한 번 생기면 없어지지 않아서 제출할 때는 다시 확인하지 않아요.
     */
    private fun requireScale(userId: Long) {
        if (!scaleService.hasScale(userId)) {
            throw ApiException(ErrorCode.SCALE_REQUIRED, "user $userId has no scale")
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

        /**
         * 결과를 낼 수 있는 최소 인원이에요 (#17 제안). 전원 제출이면 참여 중인 인원, 만든 사람이 낼 때는 제출한 인원으로 봐요.
         * 1명이면 만든 사람이 친구가 들어오기 전에 먼저 내는 순간 결과가 나와서 약속이 닫혀요.
         */
        private const val MIN_RESULT_PARTICIPANTS = 2

        /** 결과가 나온 약속. 피드백 대상이에요 */
        private val RESULTED_STATUSES = listOf(AppointmentStatus.RESULTED, AppointmentStatus.DONE)
    }
}
