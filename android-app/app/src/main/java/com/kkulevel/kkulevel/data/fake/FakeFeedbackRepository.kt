package com.kkulevel.kkulevel.data.fake

import com.kkulevel.kkulevel.core.network.KkuApiException
import com.kkulevel.kkulevel.data.model.AppointmentStatus
import com.kkulevel.kkulevel.data.model.FeedbackAnswer
import com.kkulevel.kkulevel.data.model.FeedbackResponse
import com.kkulevel.kkulevel.data.model.PendingFeedback
import com.kkulevel.kkulevel.data.repository.SharedStateFeedbackRepository
import java.time.Clock
import java.time.OffsetDateTime
import java.time.temporal.ChronoUnit

/** 메모리에만 저장하는 피드백 저장소예요. */
class FakeFeedbackRepository(
    private val clock: Clock = seoulClock(),
    private val latencyMillis: Long = 0,
) : SharedStateFeedbackRepository() {
    private val lock = Any()
    private val items = mutableListOf<PendingFeedback>()
    private val submitted = mutableMapOf<Long, FeedbackAnswer>()

    init {
        val today = OffsetDateTime.now(clock).truncatedTo(ChronoUnit.DAYS)
        items +=
            PendingFeedback(
                appointmentId = 3,
                title = "을지로 저녁",
                startsAt = today.minusDays(1).withHour(19),
                status = AppointmentStatus.RESULTED,
                myLevel = 4,
                otherNicknames = listOf("지훈", "민지"),
            )
        items +=
            PendingFeedback(
                appointmentId = 4,
                title = "지난 주 홍대 카페",
                startsAt = today.minusDays(8).withHour(14),
                status = AppointmentStatus.DONE,
                myLevel = 3,
                otherNicknames = listOf("서연"),
            )
    }

    private val seedItems = items.toList()

    override fun resetAccountData() {
        synchronized(lock) {
            items.clear()
            items.addAll(seedItems)
            submitted.clear()
        }
    }

    override suspend fun fetchPending(): List<PendingFeedback> {
        fakeLatency(latencyMillis)
        return synchronized(lock) { items.sortedByDescending { it.startsAt } }
    }

    override suspend fun submitFeedback(
        appointmentId: Long,
        answer: FeedbackAnswer,
    ): FeedbackResponse {
        fakeLatency(latencyMillis)
        synchronized(lock) {
            if (appointmentId in submitted) throw KkuApiException("FEEDBACK_ALREADY_SUBMITTED", 409)
            if (!items.removeAll { it.appointmentId == appointmentId }) {
                throw KkuApiException("FEEDBACK_NOT_ALLOWED", 403)
            }
            submitted[appointmentId] = answer
        }
        return FeedbackResponse(appointmentId, answer, OffsetDateTime.now(clock))
    }
}
