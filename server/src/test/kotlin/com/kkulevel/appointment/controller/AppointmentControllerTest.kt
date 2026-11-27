package com.kkulevel.appointment.controller

import com.kkulevel.support.IntegrationTest
import com.kkulevel.support.TestTokens
import org.assertj.core.api.Assertions.assertThat
import org.hamcrest.Matchers.matchesPattern
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.patch
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.put
import tools.jackson.databind.ObjectMapper

@IntegrationTest
class AppointmentControllerTest(
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val jdbcTemplate: JdbcTemplate,
    @Autowired private val objectMapper: ObjectMapper,
) {
    @AfterEach
    fun cleanUp() {
        jdbcTemplate.update("DELETE FROM appointment_participants")
        jdbcTemplate.update("DELETE FROM appointments")
    }

    // 생성

    @Test
    fun `약속을 만들면 201과 초대 코드를 돌려주고 만든 사람도 참여자가 된다`() {
        create(CREATOR, title = "  토요일 성수 브런치 ", place = "성수역 3번 출구").andExpect {
            status { isCreated() }
            jsonPath("$.id") { isNumber() }
            jsonPath("$.title") { value("토요일 성수 브런치") }
            jsonPath("$.starts_at") { value("2026-12-05T11:30:00+09:00") }
            jsonPath("$.place") { value("성수역 3번 출구") }
            jsonPath("$.status") { value("collecting") }
            jsonPath("$.invite_code") { value(matchesPattern("[A-Z2-9]{6}")) }
            jsonPath("$.created_by_me") { value(true) }
            jsonPath("$.my_level") { value(null) }
            jsonPath("$.submitted_count") { value(0) }
            jsonPath("$.participant_count") { value(1) }
            jsonPath("$.participants.length()") { value(1) }
            jsonPath("$.participants[0].is_me") { value(true) }
            jsonPath("$.participants[0].is_creator") { value(true) }
            jsonPath("$.participants[0].submitted") { value(false) }
        }
    }

    @Test
    fun `장소는 빼거나 비워 두면 null이다`() {
        create(CREATOR, place = null).andExpect { jsonPath("$.place") { value(null) } }
        create(CREATOR, place = "   ").andExpect { jsonPath("$.place") { value(null) } }
    }

    @Test
    fun `이름이 비었거나 일시가 없으면 400을 돌려준다`() {
        post(CREATOR, "/appointments", """{"title": " ", "starts_at": "$STARTS_AT"}""").andExpect {
            status { isBadRequest() }
            jsonPath("$.error.code") { value("INVALID_REQUEST") }
        }
        post(CREATOR, "/appointments", """{"title": "브런치"}""").andExpect {
            status { isBadRequest() }
            jsonPath("$.error.code") { value("INVALID_REQUEST") }
        }
    }

    @Test
    fun `토큰이 없으면 401을 돌려준다`() {
        mockMvc.get("/appointments").andExpect { status { isUnauthorized() } }
    }

    // 목록·상세

    @Test
    fun `목록에는 참여 중인 약속만 시작 시각 순으로 나오고 제출 수와 참여 인원이 맞다`() {
        val later = createAndGetId(CREATOR, startsAt = "2026-12-20T19:00:00+09:00")
        val earlier = createAndGetId(CREATOR, startsAt = "2026-12-01T12:00:00+09:00")
        val cancelled = createAndGetId(CREATOR)
        join(FRIEND, inviteCodeOf(later))
        submitLevel(FRIEND, later, 4)
        post(CREATOR, "/appointments/$cancelled/cancel")

        get(CREATOR, "/appointments").andExpect {
            status { isOk() }
            jsonPath("$.items.length()") { value(2) }
            jsonPath("$.items[0].id") { value(earlier) }
            jsonPath("$.items[0].participant_count") { value(1) }
            jsonPath("$.items[1].id") { value(later) }
            jsonPath("$.items[1].created_by_me") { value(true) }
            jsonPath("$.items[1].my_submitted") { value(false) }
            jsonPath("$.items[1].submitted_count") { value(1) }
            jsonPath("$.items[1].participant_count") { value(2) }
        }
        get(FRIEND, "/appointments").andExpect {
            jsonPath("$.items.length()") { value(1) }
            jsonPath("$.items[0].created_by_me") { value(false) }
            jsonPath("$.items[0].my_submitted") { value(true) }
        }
        get(STRANGER, "/appointments").andExpect { jsonPath("$.items.length()") { value(0) } }
    }

    @Test
    fun `참여하지 않은 약속은 403, 없는 약속은 404를 돌려준다`() {
        val id = createAndGetId(CREATOR)

        get(STRANGER, "/appointments/$id").andExpect {
            status { isForbidden() }
            jsonPath("$.error.code") { value("APPOINTMENT_FORBIDDEN") }
        }
        get(CREATOR, "/appointments/999999").andExpect {
            status { isNotFound() }
            jsonPath("$.error.code") { value("APPOINTMENT_NOT_FOUND") }
        }
    }

    // 초대 코드

    @Test
    fun `초대 코드로 미리보고 참여하면 참여 인원이 늘고 내 응답 상태가 joined가 된다`() {
        val id = createAndGetId(CREATOR, place = "성수")
        val code = inviteCodeOf(id)

        get(FRIEND, "/appointments/invites/${code.lowercase()}").andExpect {
            status { isOk() }
            jsonPath("$.id") { value(id) }
            jsonPath("$.title") { value("브런치") }
            jsonPath("$.place") { value("성수") }
            jsonPath("$.status") { value("collecting") }
            jsonPath("$.participant_count") { value(1) }
            jsonPath("$.my_status") { value(null) }
            jsonPath("$.invite_code") { doesNotExist() }
        }

        join(FRIEND, code).andExpect {
            status { isOk() }
            jsonPath("$.id") { value(id) }
            jsonPath("$.created_by_me") { value(false) }
            jsonPath("$.participant_count") { value(2) }
            jsonPath("$.participants[1].is_me") { value(true) }
            jsonPath("$.participants[1].is_creator") { value(false) }
        }
        get(FRIEND, "/appointments/invites/$code").andExpect { jsonPath("$.my_status") { value("joined") } }
    }

    @Test
    fun `이미 참여 중인 사람이 다시 참여하면 한 번만 들어간다`() {
        val code = inviteCodeOf(createAndGetId(CREATOR))
        join(FRIEND, code)

        join(FRIEND, code).andExpect {
            status { isOk() }
            jsonPath("$.participant_count") { value(2) }
        }
        join(CREATOR, code).andExpect { jsonPath("$.participant_count") { value(2) } }
    }

    @Test
    fun `없는 초대 코드는 404 INVITE_CODE_NOT_FOUND를 돌려준다`() {
        get(FRIEND, "/appointments/invites/ZZZZZZ").andExpect {
            status { isNotFound() }
            jsonPath("$.error.code") { value("INVITE_CODE_NOT_FOUND") }
        }
        join(FRIEND, "ZZZZZZ").andExpect {
            status { isNotFound() }
            jsonPath("$.error.code") { value("INVITE_CODE_NOT_FOUND") }
        }
    }

    @Test
    fun `거절하면 204이고 목록에 나오지 않으며, 나중에 다시 참여할 수 있다`() {
        val id = createAndGetId(CREATOR)
        val code = inviteCodeOf(id)

        post(FRIEND, "/appointments/$id/decline").andExpect { status { isNoContent() } }
        post(FRIEND, "/appointments/$id/decline").andExpect { status { isNoContent() } }
        get(FRIEND, "/appointments/invites/$code").andExpect {
            jsonPath("$.my_status") { value("declined") }
            jsonPath("$.participant_count") { value(1) }
        }
        get(FRIEND, "/appointments").andExpect { jsonPath("$.items.length()") { value(0) } }
        get(FRIEND, "/appointments/$id").andExpect { status { isForbidden() } }

        join(FRIEND, code).andExpect { jsonPath("$.participant_count") { value(2) } }
    }

    @Test
    fun `참여 중인 사람은 거절할 수 없다`() {
        val id = createAndGetId(CREATOR)
        join(FRIEND, inviteCodeOf(id))

        post(FRIEND, "/appointments/$id/decline").andExpect {
            status { isConflict() }
            jsonPath("$.error.code") { value("APPOINTMENT_ALREADY_JOINED") }
        }
        post(CREATOR, "/appointments/$id/decline").andExpect {
            status { isConflict() }
            jsonPath("$.error.code") { value("APPOINTMENT_ALREADY_JOINED") }
        }
    }

    // 레벨 제출

    @Test
    fun `레벨을 제출하면 내 레벨과 제출 수가 바뀌고, 다시 제출하면 고쳐진다`() {
        val id = createAndGetId(CREATOR)
        join(FRIEND, inviteCodeOf(id))

        submitLevel(CREATOR, id, 3).andExpect {
            status { isOk() }
            jsonPath("$.my_level") { value(3) }
            jsonPath("$.submitted_count") { value(1) }
            jsonPath("$.participants[0].submitted") { value(true) }
            jsonPath("$.participants[1].submitted") { value(false) }
        }
        submitLevel(CREATOR, id, 5).andExpect {
            jsonPath("$.my_level") { value(5) }
            jsonPath("$.submitted_count") { value(1) }
        }
        get(CREATOR, "/appointments/$id").andExpect { jsonPath("$.my_level") { value(5) } }
    }

    @Test
    fun `범위 밖 레벨은 400, 참여하지 않은 약속은 403을 돌려준다`() {
        val id = createAndGetId(CREATOR)

        submitLevel(CREATOR, id, 6).andExpect {
            status { isBadRequest() }
            jsonPath("$.error.code") { value("INVALID_REQUEST") }
        }
        submitLevel(CREATOR, id, 0).andExpect { status { isBadRequest() } }
        submitLevel(STRANGER, id, 3).andExpect {
            status { isForbidden() }
            jsonPath("$.error.code") { value("APPOINTMENT_FORBIDDEN") }
        }
    }

    @Test
    fun `결과가 나온 약속에는 레벨을 고치거나 새로 참여할 수 없다`() {
        val id = createAndGetId(CREATOR)
        submitLevel(CREATOR, id, 3)
        jdbcTemplate.update("UPDATE appointments SET status = 'resulted' WHERE id = ?", id)

        submitLevel(CREATOR, id, 4).andExpect {
            status { isConflict() }
            jsonPath("$.error.code") { value("APPOINTMENT_NOT_COLLECTING") }
        }
        join(FRIEND, inviteCodeOf(id)).andExpect {
            status { isConflict() }
            jsonPath("$.error.code") { value("APPOINTMENT_NOT_COLLECTING") }
        }
        post(FRIEND, "/appointments/$id/decline").andExpect { status { isConflict() } }
        get(CREATOR, "/appointments/$id").andExpect { jsonPath("$.my_level") { value(3) } }
    }

    // 수정·취소

    @Test
    fun `만든 사람은 이름·일시·장소를 고칠 수 있다`() {
        val id = createAndGetId(CREATOR, place = "성수")

        patch(
            CREATOR,
            "/appointments/$id",
            """{"title": "일요일 브런치", "starts_at": "2026-12-06T12:00:00+09:00"}""",
        ).andExpect {
            status { isOk() }
            jsonPath("$.title") { value("일요일 브런치") }
            jsonPath("$.starts_at") { value("2026-12-06T12:00:00+09:00") }
            jsonPath("$.place") { value(null) }
        }
    }

    @Test
    fun `만든 사람이 아니면 수정과 취소가 403이다`() {
        val id = createAndGetId(CREATOR)
        join(FRIEND, inviteCodeOf(id))

        patch(FRIEND, "/appointments/$id", """{"title": "바꿈", "starts_at": "$STARTS_AT"}""").andExpect {
            status { isForbidden() }
            jsonPath("$.error.code") { value("APPOINTMENT_FORBIDDEN") }
        }
        post(FRIEND, "/appointments/$id/cancel").andExpect {
            status { isForbidden() }
            jsonPath("$.error.code") { value("APPOINTMENT_FORBIDDEN") }
        }
        get(CREATOR, "/appointments/$id").andExpect {
            jsonPath("$.title") { value("브런치") }
            jsonPath("$.status") { value("collecting") }
        }
    }

    @Test
    fun `취소하면 204이고 상태가 cancelled가 되며, 다시 취소하거나 고칠 수 없다`() {
        val id = createAndGetId(CREATOR)

        post(CREATOR, "/appointments/$id/cancel").andExpect { status { isNoContent() } }

        get(CREATOR, "/appointments/$id").andExpect { jsonPath("$.status") { value("cancelled") } }
        post(CREATOR, "/appointments/$id/cancel").andExpect {
            status { isConflict() }
            jsonPath("$.error.code") { value("APPOINTMENT_ALREADY_CANCELLED") }
        }
        patch(CREATOR, "/appointments/$id", """{"title": "바꿈", "starts_at": "$STARTS_AT"}""").andExpect {
            status { isConflict() }
            jsonPath("$.error.code") { value("APPOINTMENT_ALREADY_CANCELLED") }
        }
        submitLevel(CREATOR, id, 3).andExpect { status { isConflict() } }
    }

    // 비공개 규칙 (A-8, PLAN §10)

    @Test
    fun `다른 참여자의 selected_level은 어떤 응답에도 나오지 않는다`() {
        val levels = mapOf(CREATOR to 2, FRIEND to 4, OTHER_FRIEND to 5)
        val id = createAndGetId(CREATOR)
        val code = inviteCodeOf(id)
        val responses = mutableListOf<Pair<Long, String>>()

        responses += FRIEND to body(join(FRIEND, code))
        responses += OTHER_FRIEND to body(join(OTHER_FRIEND, code))
        levels.forEach { (user, level) -> responses += user to body(submitLevel(user, id, level)) }
        levels.keys.forEach { user ->
            responses += user to body(get(user, "/appointments/$id"))
            responses += user to body(get(user, "/appointments"))
            responses += user to body(get(user, "/appointments/invites/$code"))
        }
        responses += STRANGER to body(get(STRANGER, "/appointments/invites/$code"))

        responses.forEach { (user, json) ->
            val keys = collectKeys(objectMapper.readValue(json, Any::class.java))
            assertThat(keys).describedAs("user $user: $json").doesNotContain("selected_level", "level", "result_level")
            // 레벨 값을 담는 필드는 내 것(my_level)뿐이에요
            assertThat(keys.filter { "level" in it }).describedAs("user $user: $json").allMatch { it == "my_level" }
        }
        levels.forEach { (user, level) ->
            get(user, "/appointments/$id").andExpect { jsonPath("$.my_level") { value(level) } }
        }
    }

    private fun collectKeys(node: Any?): Set<String> =
        when (node) {
            is Map<*, *> -> node.keys.map { it.toString() }.toSet() + node.values.flatMap { collectKeys(it) }
            is List<*> -> node.flatMap { collectKeys(it) }.toSet()
            else -> emptySet()
        }

    // 도우미

    private fun create(
        userId: Long,
        title: String = "브런치",
        startsAt: String = STARTS_AT,
        place: String? = null,
    ): ResultActionsDsl {
        val placeJson = place?.let { """, "place": "$it"""" } ?: ""
        return post(userId, "/appointments", """{"title": "$title", "starts_at": "$startsAt"$placeJson}""")
    }

    private fun createAndGetId(
        userId: Long,
        startsAt: String = STARTS_AT,
        place: String? = null,
    ): Long = (field(create(userId, startsAt = startsAt, place = place), "id") as Number).toLong()

    private fun inviteCodeOf(appointmentId: Long): String =
        jdbcTemplate.queryForObject("SELECT invite_code FROM appointments WHERE id = ?", String::class.java, appointmentId)
            ?: error("appointment $appointmentId not found")

    private fun join(
        userId: Long,
        inviteCode: String,
    ) = post(userId, "/appointments/join", """{"invite_code": "$inviteCode"}""")

    private fun submitLevel(
        userId: Long,
        appointmentId: Long,
        level: Int,
    ) = mockMvc.put("/appointments/$appointmentId/my-level") {
        header("Authorization", TestTokens.bearer(userId))
        contentType = MediaType.APPLICATION_JSON
        content = """{"level": $level}"""
    }

    private fun get(
        userId: Long,
        path: String,
    ) = mockMvc.get(path) { header("Authorization", TestTokens.bearer(userId)) }

    private fun post(
        userId: Long,
        path: String,
        json: String? = null,
    ) = mockMvc.post(path) {
        header("Authorization", TestTokens.bearer(userId))
        if (json != null) {
            contentType = MediaType.APPLICATION_JSON
            content = json
        }
    }

    private fun patch(
        userId: Long,
        path: String,
        json: String,
    ) = mockMvc.patch(path) {
        header("Authorization", TestTokens.bearer(userId))
        contentType = MediaType.APPLICATION_JSON
        content = json
    }

    private fun body(result: ResultActionsDsl): String =
        result
            .andExpect { status { is2xxSuccessful() } }
            .andReturn()
            .response
            .getContentAsString(Charsets.UTF_8)

    private fun field(
        result: ResultActionsDsl,
        name: String,
    ): Any? = objectMapper.readValue(body(result), Map::class.java)[name]

    companion object {
        private const val CREATOR = 1L
        private const val FRIEND = 2L
        private const val OTHER_FRIEND = 3L
        private const val STRANGER = 4L
        private const val STARTS_AT = "2026-12-05T11:30:00+09:00"
    }
}
