package com.kkulevel.appointment.service

import com.kkulevel.appointment.domain.Appointment
import com.kkulevel.appointment.domain.AppointmentParticipant
import com.kkulevel.appointment.domain.AppointmentParticipantRepository
import com.kkulevel.appointment.domain.AppointmentRepository
import com.kkulevel.appointment.domain.AppointmentStatus
import com.kkulevel.appointment.domain.InviteCode
import com.kkulevel.appointment.domain.ParticipantStatus
import com.kkulevel.appointment.dto.FeedbackTarget
import com.kkulevel.appointment.dto.PastAppointment
import com.kkulevel.support.IntegrationTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

/** feedback이 부르는 지난 약속 조회 (#20). */
@IntegrationTest
class AppointmentServiceTest(
    @Autowired private val appointmentService: AppointmentService,
    @Autowired private val appointmentRepository: AppointmentRepository,
    @Autowired private val participantRepository: AppointmentParticipantRepository,
    @Autowired private val jdbcTemplate: JdbcTemplate,
) {
    @AfterEach
    fun cleanUp() {
        jdbcTemplate.update("DELETE FROM appointment_participants")
        jdbcTemplate.update("DELETE FROM appointments")
    }

    // findPastAppointments

    @Test
    fun `지난 약속 중 결과가 나온 것만 최근 순으로 돌려주고 my_level은 선택 레벨이 아니라 내 결과 레벨이다`() {
        val now = OffsetDateTime.now(SEOUL).truncatedTo(ChronoUnit.SECONDS)
        // 나는 3을 골랐고, 공통 레벨을 내 스케일로 되돌린 결과는 4예요
        val brunch = save("성수 브런치", now.minusDays(2), joined = mapOf(ME to 4, FRIEND to 2), selected = mapOf(ME to 3))
        val dinner = save("을지로 저녁", now.minusDays(5), AppointmentStatus.DONE, joined = mapOf(ME to 3, FRIEND to 5))
        save("입력받는 중", now.minusDays(1), AppointmentStatus.COLLECTING, joined = mapOf(ME to null, FRIEND to null))
        save("취소됨", now.minusDays(1), AppointmentStatus.CANCELLED, joined = mapOf(ME to null))
        save("결과는 나왔지만 아직 안 만남", now.plusDays(1), joined = mapOf(ME to 4, FRIEND to 4))
        save("거절한 약속", now.minusDays(1), joined = mapOf(FRIEND to 3), declined = listOf(ME))
        save("남의 약속", now.minusDays(1), joined = mapOf(FRIEND to 3, STRANGER to 2))

        // DB에서 읽은 시각은 오프셋이 다를 수 있어서 서울 시각으로 맞춰 비교해요
        val past = appointmentService.findPastAppointments(ME).map { it.copy(startsAt = it.startsAt.withOffsetSameInstant(SEOUL)) }

        assertThat(past).containsExactly(
            PastAppointment(
                brunch.id,
                "성수 브런치",
                brunch.startsAt,
                AppointmentStatus.RESULTED,
                myLevel = 4,
                otherNicknames = listOf("테스트$FRIEND"),
            ),
            PastAppointment(
                dinner.id,
                "을지로 저녁",
                dinner.startsAt,
                AppointmentStatus.DONE,
                myLevel = 3,
                otherNicknames = listOf("테스트$FRIEND"),
            ),
        )
    }

    @Test
    fun `레벨을 내지 않은 약속도 돌려주고 my_level은 null이다`() {
        val now = OffsetDateTime.now(SEOUL)
        val walk = save("동네 산책", now.minusDays(1), joined = mapOf(ME to null, FRIEND to 2, STRANGER to 5))

        val past = appointmentService.findPastAppointments(ME).single()

        assertThat(past.appointmentId).isEqualTo(walk.id)
        assertThat(past.myLevel).isNull()
    }

    @Test
    fun `other_nicknames는 나를 뺀 참여 중인 사람을 참여한 순서로 담고 닉네임이 없거나 거절한 사람은 뺀다`() {
        val noNickname = userWithoutNickname()
        save(
            "동네 산책",
            OffsetDateTime.now(SEOUL).minusDays(1),
            joined = mapOf(STRANGER to 3, ME to 2, noNickname to 4, FRIEND to 1),
            declined = listOf(DECLINER),
        )

        assertThat(appointmentService.findPastAppointments(ME).single().otherNicknames).containsExactly("테스트$STRANGER", "테스트$FRIEND")
    }

    @Test
    fun `참여한 약속이 없으면 빈 목록이다`() {
        save("남의 약속", OffsetDateTime.now(SEOUL).minusDays(1), joined = mapOf(FRIEND to 3))

        assertThat(appointmentService.findPastAppointments(ME)).isEmpty()
    }

    // findFeedbackTargets

    @Test
    fun `startedAfter부터 startedBefore 전까지 시작한 결과 나온 약속과 참여 중인 사람 전원을 오래된 순으로 돌려준다`() {
        val brunch = save("성수 브런치", STARTED_BEFORE.minusHours(1), joined = mapOf(ME to 4, FRIEND to null), declined = listOf(STRANGER))
        val dinner = save("을지로 저녁", STARTED_BEFORE.minusDays(2), AppointmentStatus.DONE, joined = mapOf(FRIEND to 3))
        val earliest = save("딱 startedAfter에 시작", STARTED_AFTER, joined = mapOf(ME to 2))
        save("startedAfter보다 먼저 시작", STARTED_AFTER.minusMinutes(1), joined = mapOf(ME to 4))
        save("딱 startedBefore에 시작", STARTED_BEFORE, joined = mapOf(ME to 4))
        save("입력받는 중", STARTED_BEFORE.minusHours(1), AppointmentStatus.COLLECTING, joined = mapOf(ME to 2))
        save("취소됨", STARTED_BEFORE.minusHours(1), AppointmentStatus.CANCELLED, joined = mapOf(ME to null))

        val targets = appointmentService.findFeedbackTargets(STARTED_AFTER, STARTED_BEFORE)

        assertThat(targets.map { it.appointmentId }).containsExactly(earliest.id, dinner.id, brunch.id)
        assertThat(targets[1]).isEqualTo(FeedbackTarget(dinner.id, "을지로 저녁", listOf(FRIEND)))
        assertThat(targets[2].title).isEqualTo("성수 브런치")
        assertThat(targets[2].userIds).containsExactlyInAnyOrder(ME, FRIEND)
    }

    @Test
    fun `시작한 지 오래됐어도 결과가 범위 안에 나왔으면 들어가고, 결과가 아직 범위 뒤면 빠진다`() {
        // 범위는 [11-24 00:00, 11-27 00:00)예요. 시작 시각과 결과가 나온 시각 중 늦은 쪽으로 봐요 (#99)
        val resultedAtAfter =
            save("딱 startedAfter에 결과", STARTED_AFTER.minusDays(5).plusHours(12), joined = mapOf(ME to 3), resultedAt = STARTED_AFTER)
        val lateResult =
            save(
                "4일 지나 결과를 낸 약속",
                STARTED_AFTER.minusDays(4).plusHours(19),
                joined = mapOf(ME to 3, FRIEND to null),
                resultedAt = STARTED_AFTER.plusDays(1).plusHours(12),
            )
        val usual =
            save(
                "약속 전에 결과가 나온 약속",
                STARTED_AFTER.plusDays(1).plusHours(19),
                joined = mapOf(ME to 4),
                resultedAt = STARTED_AFTER.minusDays(14),
            )
        save("오늘 아침 결과를 낸 약속", STARTED_AFTER.plusDays(1).plusHours(20), joined = mapOf(ME to 4), resultedAt = STARTED_BEFORE.plusHours(9))
        save("딱 startedBefore에 결과", STARTED_AFTER.plusDays(1).plusHours(21), joined = mapOf(ME to 4), resultedAt = STARTED_BEFORE)
        save("오래전 약속, 오래전 결과", STARTED_AFTER.minusDays(4).plusHours(10), joined = mapOf(ME to 4), resultedAt = STARTED_AFTER.minusDays(3))

        val targets = appointmentService.findFeedbackTargets(STARTED_AFTER, STARTED_BEFORE)

        assertThat(targets.map { it.appointmentId }).containsExactly(resultedAtAfter.id, lateResult.id, usual.id)
        assertThat(targets[1].userIds).containsExactlyInAnyOrder(ME, FRIEND)
    }

    @Test
    fun `대상 약속이 없으면 빈 목록이다`() {
        save("성수 브런치", STARTED_BEFORE.plusHours(1), joined = mapOf(ME to 4))

        assertThat(appointmentService.findFeedbackTargets(STARTED_AFTER, STARTED_BEFORE)).isEmpty()
    }

    @Test
    fun `startedAfter가 startedBefore보다 늦으면 빈 목록이다`() {
        save("성수 브런치", STARTED_BEFORE.minusHours(1), joined = mapOf(ME to 4))

        assertThat(appointmentService.findFeedbackTargets(STARTED_BEFORE, STARTED_AFTER)).isEmpty()
    }

    // countSharedAppointments

    @Test
    fun `함께 참여한 약속 수를 사람마다 세고 취소된 약속과 거절한 약속은 세지 않는다`() {
        val now = OffsetDateTime.now(SEOUL).truncatedTo(ChronoUnit.SECONDS)
        save("함께1", now.plusDays(1), AppointmentStatus.COLLECTING, joined = mapOf(ME to null, FRIEND to null))
        save("함께2", now.minusDays(3), AppointmentStatus.DONE, joined = mapOf(ME to 3, FRIEND to 3, STRANGER to 2))
        save("취소됨", now.plusDays(2), AppointmentStatus.CANCELLED, joined = mapOf(ME to null, FRIEND to null))
        save("친구가 거절", now.plusDays(3), AppointmentStatus.COLLECTING, joined = mapOf(ME to null), declined = listOf(FRIEND))
        save("내가 거절", now.plusDays(3), AppointmentStatus.COLLECTING, joined = mapOf(FRIEND to null), declined = listOf(ME))
        save("낯선 사람과", now.plusDays(4), AppointmentStatus.COLLECTING, joined = mapOf(ME to null, STRANGER to null))
        save("남들끼리", now.plusDays(4), AppointmentStatus.COLLECTING, joined = mapOf(FRIEND to null, STRANGER to null))

        val counts = appointmentService.countSharedAppointments(ME, listOf(FRIEND, STRANGER, DECLINER, FRIEND))

        assertThat(counts).isEqualTo(mapOf(FRIEND to 2, STRANGER to 2))
    }

    @Test
    fun `함께 참여한 약속 수는 빈 입력이면 빈 Map이다`() {
        assertThat(appointmentService.countSharedAppointments(ME, emptyList())).isEmpty()
    }

    /** 소셜로 가입하고 닉네임(01-C)을 정하기 전인 사용자 */
    private fun userWithoutNickname(): Long =
        checkNotNull(
            jdbcTemplate.queryForObject(
                "INSERT INTO users (login_type, provider_sub, created_at) VALUES ('kakao', ?, now()) RETURNING id",
                Long::class.java,
                "no-nickname-${java.util.UUID.randomUUID()}",
            ),
        )

    /**
     * 약속을 바로 저장해요. [joined]는 참여 중인 사람과 결과 레벨(내지 않았으면 null)이에요.
     * 결과 계산이 아직 없어서, 레벨을 낸 사람은 선택 레벨을 결과 레벨과 같은 값으로 넣어요. 다르게 넣을 사람만 [selected]에 적어요.
     * [resultedAt]을 비우면 결과가 나온 시각 없이 저장해요 (findFeedbackTargets는 이때 시작 시각만 봐요).
     */
    private fun save(
        title: String,
        startsAt: OffsetDateTime,
        status: AppointmentStatus = AppointmentStatus.RESULTED,
        joined: Map<Long, Int?>,
        declined: List<Long> = emptyList(),
        selected: Map<Long, Int> = emptyMap(),
        resultedAt: OffsetDateTime? = null,
    ): Appointment {
        val creatorId = joined.keys.first()
        val appointment =
            appointmentRepository.save(
                Appointment(
                    creatorId = creatorId,
                    title = title,
                    startsAt = startsAt,
                    place = null,
                    inviteCode = InviteCode.generate(),
                    status = status,
                    resultedAt = resultedAt,
                    createdAt = startsAt.minusDays(7),
                ),
            )
        val joinedAt = startsAt.minusDays(6)
        joined.forEach { (userId, level) ->
            participantRepository.save(
                AppointmentParticipant(
                    appointmentId = appointment.id,
                    userId = userId,
                    status = ParticipantStatus.JOINED,
                    selectedLevel = level?.let { selected[userId] ?: it },
                    submittedAt = level?.let { joinedAt },
                    resultLevel = level,
                    joinedAt = joinedAt,
                ),
            )
        }
        declined.forEach { participantRepository.save(AppointmentParticipant.declined(appointment.id, it, joinedAt)) }
        return appointment
    }

    companion object {
        private const val ME = 1L
        private const val FRIEND = 2L
        private const val STRANGER = 3L
        private const val DECLINER = 4L
        private val SEOUL = ZoneOffset.ofHours(9)
        private val STARTED_BEFORE = OffsetDateTime.of(2026, 11, 27, 0, 0, 0, 0, SEOUL)

        // 스케줄러가 넘길 값처럼 3일 전이에요
        private val STARTED_AFTER = STARTED_BEFORE.minusDays(3)
    }
}
