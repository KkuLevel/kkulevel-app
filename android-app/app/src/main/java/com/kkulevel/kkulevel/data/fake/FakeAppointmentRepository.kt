package com.kkulevel.kkulevel.data.fake

import com.kkulevel.kkulevel.core.network.KkuApiException
import com.kkulevel.kkulevel.data.model.AppointmentDetail
import com.kkulevel.kkulevel.data.model.AppointmentParticipant
import com.kkulevel.kkulevel.data.model.AppointmentResult
import com.kkulevel.kkulevel.data.model.AppointmentStatus
import com.kkulevel.kkulevel.data.model.AppointmentSummary
import com.kkulevel.kkulevel.data.model.CreateAppointmentRequest
import com.kkulevel.kkulevel.data.model.InvitePreview
import com.kkulevel.kkulevel.data.model.ParticipantStatus
import com.kkulevel.kkulevel.data.model.UpdateAppointmentRequest
import com.kkulevel.kkulevel.data.repository.AppointmentRepository
import java.time.Clock
import java.time.OffsetDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.floor
import kotlin.random.Random

/**
 * 메모리에만 저장하는 약속 저장소예요. 서버와 같은 규칙으로 동작해요.
 * 상태마다 약속이 하나씩 있고, 초대 코드 `ABC123`으로 아직 참여하지 않은 약속에 들어올 수 있어요.
 */
class FakeAppointmentRepository(
    private val clock: Clock = seoulClock(),
    private val latencyMillis: Long = 0,
    /** false면 서버처럼 약속을 만들거나 참여할 때 409 SCALE_REQUIRED예요 */
    private val hasScale: Boolean = true,
    private val random: Random = Random.Default,
) : AppointmentRepository {
    private class Member(
        val nickname: String?,
        var level: Int?,
        var joined: Boolean = true,
    )

    private class Item(
        val id: Long,
        var title: String,
        var startsAt: OffsetDateTime,
        var place: String?,
        val inviteCode: String,
        val creator: Long,
        var status: AppointmentStatus,
        /** 사용자 id → 참여 상태. 참여한 순서를 지켜요 */
        val members: LinkedHashMap<Long, Member>,
    ) {
        val joined get() = members.values.filter { it.joined }
    }

    private val lock = Any()
    private val items = LinkedHashMap<Long, Item>()
    private var nextId = 100L

    init {
        val today = OffsetDateTime.now(clock).truncatedTo(ChronoUnit.DAYS)

        fun at(
            days: Long,
            hour: Int,
            minute: Int = 0,
        ) = today.plusDays(days).withHour(hour).withMinute(minute)

        fun add(
            id: Long,
            title: String,
            startsAt: OffsetDateTime,
            place: String?,
            code: String,
            creator: Long,
            status: AppointmentStatus,
            members: List<Triple<Long, String?, Int?>>,
        ) {
            items[id] =
                Item(
                    id, title, startsAt, place, code, creator, status,
                    LinkedHashMap(members.associate { (user, nickname, level) -> user to Member(nickname, level) }),
                )
        }
        add(
            1, "토요일 성수 브런치", at(3, 11, 30), "성수역 3번 출구", "K7Q2MX", FAKE_ME, AppointmentStatus.COLLECTING,
            listOf(Triple(FAKE_ME, null, null), Triple(2L, "민지", 4), Triple(3L, "서연", null)),
        )
        add(
            2, "동아리 회식", at(7, 19), "흑석역 근처", "DNG24H", 2L, AppointmentStatus.COLLECTING,
            listOf(Triple(2L, "민지", 3), Triple(FAKE_ME, null, 3), Triple(4L, "지훈", 3), Triple(5L, "현우", null)),
        )
        add(
            3, "을지로 저녁", at(-1, 19), "을지로3가", "ELJ23R", 4L, AppointmentStatus.RESULTED,
            listOf(Triple(4L, "지훈", 4), Triple(FAKE_ME, null, 4), Triple(2L, "민지", 5)),
        )
        add(
            4, "지난 주 홍대 카페", at(-8, 14), null, "HDC88P", FAKE_ME, AppointmentStatus.DONE,
            listOf(Triple(FAKE_ME, null, 2), Triple(3L, "서연", 3)),
        )
        add(
            5, "취소된 한강 피크닉", at(5, 15), "여의도 한강공원", "HNG55C", FAKE_ME, AppointmentStatus.CANCELLED,
            listOf(Triple(FAKE_ME, null, null), Triple(5L, "현우", 3)),
        )
        // 아직 참여하지 않은 약속. 초대 코드로 들어와요
        add(
            6, "지훈이랑 영화", at(2, 15), "용산 CGV", "ABC123", 4L, AppointmentStatus.COLLECTING,
            listOf(Triple(4L, "지훈", null)),
        )
    }

    override suspend fun getAppointments(): List<AppointmentSummary> {
        fakeLatency(latencyMillis)
        return synchronized(lock) {
            items.values
                .filter { it.status != AppointmentStatus.CANCELLED && it.members[FAKE_ME]?.joined == true }
                .sortedBy { it.startsAt }
                .map { it.toSummary() }
        }
    }

    override suspend fun getAppointment(id: Long): AppointmentDetail {
        fakeLatency(latencyMillis)
        return synchronized(lock) {
            val item = get(id)
            requireJoined(item)
            item.toDetail()
        }
    }

    override suspend fun createAppointment(request: CreateAppointmentRequest): AppointmentDetail {
        fakeLatency(latencyMillis)
        // 서버처럼 요청 검사(400)를 스케일 검사(409)보다 먼저 해요
        val title = request.title.trim()
        if (title.isEmpty() || title.length > 50) throw KkuApiException("INVALID_REQUEST", 400)
        requireScale()
        return synchronized(lock) {
            val id = nextId++
            val item =
                Item(
                    id, title, request.startsAt, cleanPlace(request.place), newCode(), FAKE_ME,
                    AppointmentStatus.COLLECTING, linkedMapOf(FAKE_ME to Member(null, null)),
                )
            items[id] = item
            item.toDetail()
        }
    }

    override suspend fun updateAppointment(
        id: Long,
        request: UpdateAppointmentRequest,
    ): AppointmentDetail {
        fakeLatency(latencyMillis)
        val title = request.title.trim()
        if (title.isEmpty() || title.length > 50) throw KkuApiException("INVALID_REQUEST", 400)
        return synchronized(lock) {
            val item = createdByMe(id)
            if (item.status == AppointmentStatus.CANCELLED) throw KkuApiException("APPOINTMENT_ALREADY_CANCELLED", 409)
            item.title = title
            item.startsAt = request.startsAt
            item.place = cleanPlace(request.place)
            item.toDetail()
        }
    }

    override suspend fun cancelAppointment(id: Long) {
        fakeLatency(latencyMillis)
        synchronized(lock) {
            val item = createdByMe(id)
            if (item.status == AppointmentStatus.CANCELLED) throw KkuApiException("APPOINTMENT_ALREADY_CANCELLED", 409)
            item.status = AppointmentStatus.CANCELLED
        }
    }

    override suspend fun getInvite(inviteCode: String): InvitePreview {
        fakeLatency(latencyMillis)
        return synchronized(lock) {
            val item = byCode(inviteCode)
            val mine = item.members[FAKE_ME]
            InvitePreview(
                id = item.id,
                title = item.title,
                startsAt = item.startsAt,
                place = item.place,
                status = item.status,
                participantCount = item.joined.size,
                myStatus = mine?.let { if (it.joined) ParticipantStatus.JOINED else ParticipantStatus.DECLINED },
            )
        }
    }

    override suspend fun joinAppointment(inviteCode: String): AppointmentDetail {
        fakeLatency(latencyMillis)
        return synchronized(lock) {
            val item = byCode(inviteCode)
            val mine = item.members[FAKE_ME]
            if (mine?.joined == true) return@synchronized item.toDetail()
            requireCollecting(item)
            requireScale()
            if (mine == null) item.members[FAKE_ME] = Member(null, null) else mine.joined = true
            item.toDetail()
        }
    }

    override suspend fun declineAppointment(id: Long) {
        fakeLatency(latencyMillis)
        synchronized(lock) {
            val item = get(id)
            requireCollecting(item)
            val mine = item.members[FAKE_ME]
            when {
                mine == null -> item.members[FAKE_ME] = Member(null, null, joined = false)
                mine.joined -> throw KkuApiException("APPOINTMENT_ALREADY_JOINED", 409)
            }
        }
    }

    override suspend fun submitMyLevel(
        id: Long,
        level: Int,
    ): AppointmentDetail {
        fakeLatency(latencyMillis)
        if (level !in 1..5) throw KkuApiException("INVALID_REQUEST", 400)
        return synchronized(lock) {
            val item = get(id)
            val mine = requireJoined(item)
            requireCollecting(item)
            mine.level = level
            // 참여 중인 사람이 2명 이상이고 전원이 냈으면 결과가 나와요
            val joined = item.joined
            if (joined.size >= 2 && joined.all { it.level != null }) item.status = AppointmentStatus.RESULTED
            item.toDetail()
        }
    }

    override suspend fun closeAppointment(id: Long): AppointmentDetail {
        fakeLatency(latencyMillis)
        return synchronized(lock) {
            val item = createdByMe(id)
            requireCollecting(item)
            if (item.joined.count { it.level != null } < 2) throw KkuApiException("APPOINTMENT_TOO_FEW_SUBMISSIONS", 409)
            item.status = AppointmentStatus.RESULTED
            item.toDetail()
        }
    }

    override suspend fun getResult(id: Long): AppointmentResult {
        fakeLatency(latencyMillis)
        return synchronized(lock) {
            val item = get(id)
            val mine = requireJoined(item)
            if (item.status != AppointmentStatus.RESULTED && item.status != AppointmentStatus.DONE) {
                throw KkuApiException("APPOINTMENT_NOT_RESULTED", 409)
            }
            // 가짜 스케일은 모두 같아서 결과 레벨은 제출한 레벨 평균을 반올림한 값이에요
            val levels = item.joined.mapNotNull { it.level }
            val common = if (levels.isEmpty()) null else floor(levels.average() + 0.5).toInt()
            AppointmentResult(resultLevel = if (mine.level == null) null else common, participantCount = levels.size)
        }
    }

    private fun Item.toSummary() =
        AppointmentSummary(
            id = id,
            title = title,
            startsAt = startsAt,
            place = place,
            status = status,
            createdByMe = creator == FAKE_ME,
            mySubmitted = members[FAKE_ME]?.level != null,
            submittedCount = joined.count { it.level != null },
            participantCount = joined.size,
        )

    private fun Item.toDetail() =
        AppointmentDetail(
            id = id,
            title = title,
            startsAt = startsAt,
            place = place,
            status = status,
            inviteCode = inviteCode,
            createdByMe = creator == FAKE_ME,
            myLevel = members[FAKE_ME]?.takeIf { it.joined }?.level,
            submittedCount = joined.count { it.level != null },
            participantCount = joined.size,
            participants =
                members.entries.filter { it.value.joined }.map { (user, member) ->
                    AppointmentParticipant(
                        isMe = user == FAKE_ME,
                        isCreator = user == creator,
                        submitted = member.level != null,
                        nickname = member.nickname,
                    )
                },
        )

    private fun get(id: Long): Item = items[id] ?: throw KkuApiException("APPOINTMENT_NOT_FOUND", 404)

    private fun byCode(code: String): Item {
        val normalized = code.trim().uppercase()
        return items.values.firstOrNull { it.inviteCode == normalized }
            ?: throw KkuApiException("INVITE_CODE_NOT_FOUND", 404)
    }

    private fun createdByMe(id: Long): Item {
        val item = get(id)
        if (item.creator != FAKE_ME) throw KkuApiException("APPOINTMENT_FORBIDDEN", 403)
        return item
    }

    private fun requireJoined(item: Item): Member =
        item.members[FAKE_ME]?.takeIf { it.joined } ?: throw KkuApiException("APPOINTMENT_FORBIDDEN", 403)

    private fun requireScale() {
        if (!hasScale) throw KkuApiException("SCALE_REQUIRED", 409)
    }

    private fun requireCollecting(item: Item) {
        if (item.status != AppointmentStatus.COLLECTING) throw KkuApiException("APPOINTMENT_NOT_COLLECTING", 409)
    }

    private fun cleanPlace(place: String?): String? = place?.trim()?.takeIf { it.isNotEmpty() }

    private fun newCode(): String = buildString { repeat(6) { append(CODE_ALPHABET[random.nextInt(CODE_ALPHABET.length)]) } }

    private companion object {
        const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    }
}
