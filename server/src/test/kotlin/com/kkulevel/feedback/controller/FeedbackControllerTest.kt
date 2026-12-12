package com.kkulevel.feedback.controller

import com.kkulevel.feedback.FeedbackFixtures
import com.kkulevel.feedback.FeedbackFixtures.Companion.SEOUL
import com.kkulevel.support.IntegrationTest
import com.kkulevel.support.TestTokens
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

@IntegrationTest
class FeedbackControllerTest(
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val jdbcTemplate: JdbcTemplate,
) {
    private val fixtures = FeedbackFixtures(jdbcTemplate)
    private val now = OffsetDateTime.now(SEOUL).truncatedTo(ChronoUnit.SECONDS)

    /** 나와 친구는 스케일이 있어요 (보정값 0). 모르는 사람은 없어요 */
    @BeforeEach
    fun setUp() {
        fixtures.scale(ME)
        fixtures.scale(FRIEND)
    }

    @AfterEach
    fun cleanUp() {
        fixtures.cleanUp()
    }

    // POST /feedback

    @Test
    fun `결과가 나온 내 지난 약속에 피드백을 남기면 201로 저장하고 내 피드백 보정값에 반영한다`() {
        val brunch = fixtures.appointment("성수 브런치", now.minusDays(1), joined = mapOf(ME to 4, FRIEND to 2))

        submit(ME, brunch, "more").andExpect {
            status { isCreated() }
            jsonPath("$.appointment_id") { value(brunch) }
            jsonPath("$.answer") { value("more") }
            jsonPath("$.created_at") { isString() }
        }

        assertThat(fixtures.feedbackRows()).containsExactly(Triple(brunch, ME, "more"))
        // 실제 ScaleService.applyFeedback: more는 보정값을 0.2 올려요 (F-4, #35)
        assertThat(fixtures.feedbackOffset(ME)).isEqualTo(0.2)
        assertThat(fixtures.feedbackOffset(FRIEND)).isEqualTo(0.0)
    }

    @Test
    fun `같은 약속에 두 번 남기면 409 FEEDBACK_ALREADY_SUBMITTED이고 보정값은 한 번만 바뀐다`() {
        val brunch = fixtures.appointment("성수 브런치", now.minusDays(1), joined = mapOf(ME to 4, FRIEND to 2))
        submit(ME, brunch, "more").andExpect { status { isCreated() } }

        submit(ME, brunch, "less").andExpect {
            status { isConflict() }
            jsonPath("$.error.code") { value("FEEDBACK_ALREADY_SUBMITTED") }
        }

        assertThat(fixtures.feedbackRows()).containsExactly(Triple(brunch, ME, "more"))
        assertThat(fixtures.feedbackOffset(ME)).isEqualTo(0.2)
    }

    @Test
    fun `다른 참여자가 이미 남긴 약속에도 내 피드백은 따로 남길 수 있다`() {
        val brunch = fixtures.appointment("성수 브런치", now.minusDays(1), joined = mapOf(ME to 4, FRIEND to 2))
        submit(FRIEND, brunch, "less").andExpect { status { isCreated() } }

        submit(ME, brunch, "similar").andExpect { status { isCreated() } }

        assertThat(fixtures.feedbackRows()).containsExactlyInAnyOrder(Triple(brunch, FRIEND, "less"), Triple(brunch, ME, "similar"))
    }

    @Test
    fun `남의 약속, 거절한 약속, 결과 전 약속, 시작 전 약속, 없는 약속은 403 FEEDBACK_NOT_ALLOWED이다`() {
        val others = fixtures.appointment("남의 약속", now.minusDays(1), joined = mapOf(FRIEND to 3, STRANGER to 2))
        val declined = fixtures.appointment("거절한 약속", now.minusDays(1), joined = mapOf(FRIEND to 3), declined = listOf(ME))
        val collecting = fixtures.appointment("입력받는 중", now.minusDays(1), "collecting", joined = mapOf(ME to null))
        val cancelled = fixtures.appointment("취소됨", now.minusDays(1), "cancelled", joined = mapOf(ME to null))
        val upcoming = fixtures.appointment("아직 안 만남", now.plusDays(1), joined = mapOf(ME to 4))

        listOf(others, declined, collecting, cancelled, upcoming, NOT_EXISTING).forEach { id ->
            submit(ME, id, "more").andExpect {
                status { isForbidden() }
                jsonPath("$.error.code") { value("FEEDBACK_NOT_ALLOWED") }
            }
        }

        assertThat(fixtures.feedbackRows()).isEmpty()
        assertThat(fixtures.feedbackOffset(ME)).isEqualTo(0.0)
    }

    @Test
    fun `스케일이 없는 사용자면 404 SCALE_NOT_FOUND이고 피드백은 남지 않는다`() {
        val brunch = fixtures.appointment("성수 브런치", now.minusDays(1), joined = mapOf(STRANGER to 3, FRIEND to 2))

        submit(STRANGER, brunch, "more").andExpect {
            status { isNotFound() }
            jsonPath("$.error.code") { value("SCALE_NOT_FOUND") }
        }

        assertThat(fixtures.feedbackRows()).isEmpty()
        get(STRANGER, "/feedback/pending").andExpect { jsonPath("$.items[0].appointment_id") { value(brunch) } }
    }

    @Test
    fun `answer가 more, similar, less가 아니거나 appointment_id가 없으면 400이다`() {
        val brunch = fixtures.appointment("성수 브런치", now.minusDays(1), joined = mapOf(ME to 4))

        post(ME, """{"appointment_id": $brunch, "answer": "MORE"}""").andExpect {
            status { isBadRequest() }
            jsonPath("$.error.code") { value("INVALID_REQUEST") }
        }
        post(ME, """{"answer": "more"}""").andExpect {
            status { isBadRequest() }
            jsonPath("$.error.code") { value("INVALID_REQUEST") }
        }
        assertThat(fixtures.feedbackRows()).isEmpty()
    }

    @Test
    fun `토큰이 없으면 401이다`() {
        mockMvc.post("/feedback").andExpect { status { isUnauthorized() } }
        mockMvc.get("/feedback/pending").andExpect { status { isUnauthorized() } }
    }

    // GET /feedback/pending

    @Test
    fun `대기 목록에서 이미 피드백을 남긴 약속은 빠지고 나머지는 최근 순으로 나온다`() {
        val brunch = fixtures.appointment("성수 브런치", now.minusDays(1), joined = mapOf(ME to 4, FRIEND to 2))
        val dinner = fixtures.appointment("을지로 저녁", now.minusDays(3), "done", joined = mapOf(ME to null, FRIEND to 5))
        val walk = fixtures.appointment("동네 산책", now.minusDays(5), joined = mapOf(ME to 2, FRIEND to 3))
        fixtures.appointment("입력받는 중", now.minusDays(1), "collecting", joined = mapOf(ME to null))
        submit(ME, walk, "similar").andExpect { status { isCreated() } }
        // 다른 사람이 남긴 피드백은 내 목록에 영향을 주지 않아요
        submit(FRIEND, brunch, "less").andExpect { status { isCreated() } }

        get(ME, "/feedback/pending").andExpect {
            status { isOk() }
            jsonPath("$.items.length()") { value(2) }
            jsonPath("$.items[0].appointment_id") { value(brunch) }
            jsonPath("$.items[0].title") { value("성수 브런치") }
            jsonPath("$.items[0].starts_at") { value(now.minusDays(1).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)) }
            jsonPath("$.items[0].status") { value("resulted") }
            jsonPath("$.items[0].my_level") { value(4) }
            jsonPath("$.items[0].other_nicknames.length()") { value(1) }
            jsonPath("$.items[0].other_nicknames[0]") { value("테스트$FRIEND") }
            jsonPath("$.items[1].appointment_id") { value(dinner) }
            jsonPath("$.items[1].status") { value("done") }
            jsonPath("$.items[1].my_level") { value(null) }
        }
    }

    @Test
    fun `시각의 초가 00이어도 응답은 초까지 적은 ISO 형식이다`() {
        // OffsetDateTime.toString은 초가 00이면 초를 생략해서, 응답 형식과 비교할 때 쓰면 안 돼요
        val startsAt = OffsetDateTime.of(2026, 11, 21, 11, 30, 0, 0, SEOUL)
        fixtures.appointment("성수 브런치", startsAt, joined = mapOf(ME to 4))

        get(ME, "/feedback/pending").andExpect {
            jsonPath("$.items[0].starts_at") { value("2026-11-21T11:30:00+09:00") }
        }
    }

    @Test
    fun `피드백을 남길 약속이 없으면 빈 목록이다`() {
        get(ME, "/feedback/pending").andExpect {
            status { isOk() }
            jsonPath("$.items.length()") { value(0) }
        }
    }

    private fun submit(
        userId: Long,
        appointmentId: Long,
        answer: String,
    ) = post(userId, """{"appointment_id": $appointmentId, "answer": "$answer"}""")

    private fun post(
        userId: Long,
        json: String,
    ) = mockMvc.post("/feedback") {
        header("Authorization", TestTokens.bearer(userId))
        contentType = MediaType.APPLICATION_JSON
        content = json
    }

    private fun get(
        userId: Long,
        path: String,
    ) = mockMvc.get(path) { header("Authorization", TestTokens.bearer(userId)) }

    companion object {
        private const val ME = 1L
        private const val FRIEND = 2L
        private const val STRANGER = 3L
        private const val NOT_EXISTING = 999_999L
    }
}
