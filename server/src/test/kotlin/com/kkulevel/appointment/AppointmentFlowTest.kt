package com.kkulevel.appointment

import com.kkulevel.support.IntegrationTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.put
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import java.util.UUID

/**
 * 새로 가입한 세 사람이 기준 착장을 평가하고 약속 하나로 결과를 받기까지를 실제 PostgreSQL(Testcontainers)로 한 번에 확인해요.
 * 테스트용 사용자(1~100)나 스케일을 미리 넣지 않고, 앱이 부르는 순서 그대로 가입 → 02 평가 → 04 → 04-B → 05 → 06을 불러요.
 *
 * 세 사람의 기준 착장 평가는 이렇게 매겨요 (기준 착장은 레벨마다 3개, 점수는 1~5로 잘라요).
 * - 엄격한 친구: 기준보다 1점 낮게 → a = 29/35, b ≈ -0.29
 * - 기준대로: 기준과 같게 → a = 1, b = 0
 * - 후한 친구: 기준보다 1점 높게 → a = 29/35, b ≈ 1.31
 */
@IntegrationTest
class AppointmentFlowTest(
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val objectMapper: ObjectMapper,
    @Autowired private val jdbcTemplate: JdbcTemplate,
) {
    @AfterEach
    fun cleanUp() {
        jdbcTemplate.update("DELETE FROM notifications")
        jdbcTemplate.update("DELETE FROM appointment_participants")
        jdbcTemplate.update("DELETE FROM appointments")
    }

    @Test
    fun `세 사람이 모두 레벨 3을 골라도 각자 기준에 맞춰 2, 3, 4를 받는다`() {
        // 01-B 가입. 02 평가 전에는 약속을 만들 수 없어서 앱이 02-0으로 보내요
        val strict = signUp("엄격한친구")
        val plain = signUp("기준대로")
        val generous = signUp("후한친구")
        create(strict).andExpect {
            status { isConflict() }
            jsonPath("$.error.code") { value("SCALE_REQUIRED") }
        }

        rateOutfits(strict, bias = -1)
        rateOutfits(plain, bias = 0)

        // 04 약속 만들기 → 10에서 초대 코드 공유
        val created = json(create(strict).andExpect { status { isCreated() } })
        val id = created["id"].asLong()
        val code = created["invite_code"].asString()

        // 04-B 미리보기 → 참여. 받은 코드를 소문자나 공백이 섞인 채 넣어도 돼요
        mockMvc.get("/appointments/invites/$code") { header(AUTHORIZATION, plain.bearer) }.andExpect {
            status { isOk() }
            jsonPath("$.title") { value(TITLE) }
            jsonPath("$.participant_count") { value(1) }
            jsonPath("$.my_status") { value(null) }
        }
        join(plain, " ${code.lowercase()} ").andExpect { status { isOk() } }

        // 평가 전에 초대 코드로 오면 02-0으로 보내고, 평가를 마치면 같은 코드로 들어와요 (#122)
        join(generous, code).andExpect {
            status { isConflict() }
            jsonPath("$.error.code") { value("SCALE_REQUIRED") }
        }
        rateOutfits(generous, bias = 1)
        join(generous, code).andExpect { jsonPath("$.participant_count") { value(3) } }

        // 05 레벨 입력. 마지막 사람이 내기 전에는 결과가 없어요
        submit(strict, id, level = 3).andExpect { jsonPath("$.status") { value("collecting") } }
        submit(plain, id, level = 3).andExpect { jsonPath("$.submitted_count") { value(2) } }
        result(plain, id).andExpect {
            status { isConflict() }
            jsonPath("$.error.code") { value("APPOINTMENT_NOT_RESULTED") }
        }

        // 10 상세에서 다른 사람은 닉네임과 냈는지만 보이고 레벨은 안 보여요 (A-8)
        val participants = json(detail(generous, id))["participants"].toList()
        val keys: Set<String> = participants.flatMap { it.propertyNames() }.toSet()
        val submitted: List<Boolean> = participants.map { it["submitted"].asBoolean() }
        val nicknames: List<String> = participants.map { it["nickname"].asString() }
        assertThat(keys).containsExactlyInAnyOrder("is_me", "is_creator", "submitted", "nickname")
        assertThat(submitted).containsExactly(true, true, false)
        assertThat(nicknames).containsExactly("엄격한친구", "기준대로", "후한친구")

        submit(generous, id, level = 3).andExpect { jsonPath("$.status") { value("resulted") } }

        // 06 결과. 공통 스케일로 바꾸면 3.97, 3, 2.03이고 평균은 3.0이에요.
        // 그걸 각자 스케일로 되돌리면 2.2, 3, 3.8 → 같은 3을 골라도 엄격하면 낮게, 후하면 높게 나와요 (C-3~C-6)
        mapOf(strict to 2, plain to 3, generous to 4).forEach { (account, level) ->
            result(account, id).andExpect {
                status { isOk() }
                jsonPath("$.result_level") { value(level) }
                jsonPath("$.participant_count") { value(3) }
            }
        }

        // 결과가 나온 뒤에는 레벨을 고칠 수 없어요 (A-7)
        submit(plain, id, level = 4).andExpect {
            status { isConflict() }
            jsonPath("$.error.code") { value("APPOINTMENT_NOT_COLLECTING") }
        }

        // 03 홈 카드와 결과 알림 (세 사람 모두 한 번씩)
        mockMvc.get("/appointments") { header(AUTHORIZATION, generous.bearer) }.andExpect {
            jsonPath("$.items.length()") { value(1) }
            jsonPath("$.items[0].status") { value("resulted") }
            jsonPath("$.items[0].my_submitted") { value(true) }
        }
        assertThat(notifiedUserIds(id, type = "result")).containsExactlyInAnyOrder(strict.id, plain.id, generous.id)
    }

    @Test
    fun `만든 사람이 결과를 내면 낸 두 사람만 계산하고 안 낸 사람은 결과 레벨 없이 끝난다`() {
        val strict = signUp("엄격한친구")
        val plain = signUp("기준대로")
        val late = signUp("늦은친구")
        rateOutfits(strict, bias = -1)
        rateOutfits(plain, bias = 0)
        rateOutfits(late, bias = 0)

        val created = json(create(strict).andExpect { status { isCreated() } })
        val id = created["id"].asLong()
        join(plain, created["invite_code"].asString()).andExpect { status { isOk() } }
        join(late, created["invite_code"].asString()).andExpect { status { isOk() } }

        submit(strict, id, level = 3).andExpect { status { isOk() } }
        submit(plain, id, level = 3).andExpect { jsonPath("$.status") { value("collecting") } }

        // 10 [지금 결과 보기]: 만든 사람만 낼 수 있어요 (C-2)
        close(plain, id).andExpect { status { isForbidden() } }
        close(strict, id).andExpect {
            status { isOk() }
            jsonPath("$.status") { value("resulted") }
        }

        // 공통 스케일로 3.97, 3 → 평균 3.48. 엄격한 친구는 2.6 → 3, 기준대로는 3.48 → 3
        mapOf(strict to 3, plain to 3).forEach { (account, level) ->
            result(account, id).andExpect {
                jsonPath("$.result_level") { value(level) }
                jsonPath("$.participant_count") { value(2) }
            }
        }
        // 안 낸 사람은 06에서 결과 레벨 없이 인원만 봐요
        result(late, id).andExpect {
            status { isOk() }
            jsonPath("$.result_level") { value(null) }
            jsonPath("$.participant_count") { value(2) }
        }
        submit(late, id, level = 3).andExpect { jsonPath("$.error.code") { value("APPOINTMENT_NOT_COLLECTING") } }
    }

    private data class Account(
        val id: Long,
        val bearer: String,
    )

    /** 01-B 이메일 가입. 가입하면 바로 로그인된 세션 토큰을 받아요 */
    private fun signUp(nickname: String): Account {
        val body =
            json(
                mockMvc
                    .post("/auth/signup") {
                        contentType = MediaType.APPLICATION_JSON
                        content =
                            objectMapper.writeValueAsString(
                                mapOf(
                                    "email" to "appointment-flow-${UUID.randomUUID()}@example.com",
                                    "password" to "abcd1234",
                                    "nickname" to nickname,
                                    "terms_agreed" to true,
                                ),
                            )
                    }.andExpect { status { isCreated() } },
            )
        return Account(id = body["user"]["id"].asLong(), bearer = "Bearer ${body["access_token"].asString()}")
    }

    /** 02 기준 착장 평가. 모든 착장에 `기준 레벨 + bias`를 1~5로 잘라 매겨요 */
    private fun rateOutfits(
        account: Account,
        bias: Int,
    ) {
        val levels =
            jdbcTemplate
                .queryForList("SELECT id, level FROM reference_outfits")
                .associate { (it["id"] as Number).toLong() to (it["level"] as Int) }
        val outfits = json(mockMvc.get("/onboarding/outfits") { header(AUTHORIZATION, account.bearer) }.andExpect { status { isOk() } })
        val ratings =
            outfits["items"].toList().map { item ->
                val outfitId = item["id"].asLong()
                mapOf("outfit_id" to outfitId, "score" to (levels.getValue(outfitId) + bias).coerceIn(1, 5))
            }
        mockMvc
            .put("/onboarding/ratings") {
                header(AUTHORIZATION, account.bearer)
                contentType = MediaType.APPLICATION_JSON
                content = objectMapper.writeValueAsString(mapOf("ratings" to ratings))
            }.andExpect { status { isOk() } }
    }

    private fun create(account: Account): ResultActionsDsl =
        mockMvc.post("/appointments") {
            header(AUTHORIZATION, account.bearer)
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("title" to TITLE, "starts_at" to startsAt()))
        }

    private fun join(
        account: Account,
        inviteCode: String,
    ): ResultActionsDsl =
        mockMvc.post("/appointments/join") {
            header(AUTHORIZATION, account.bearer)
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("invite_code" to inviteCode))
        }

    private fun submit(
        account: Account,
        id: Long,
        level: Int,
    ): ResultActionsDsl =
        mockMvc.put("/appointments/$id/my-level") {
            header(AUTHORIZATION, account.bearer)
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("level" to level))
        }

    private fun detail(
        account: Account,
        id: Long,
    ): ResultActionsDsl = mockMvc.get("/appointments/$id") { header(AUTHORIZATION, account.bearer) }

    private fun close(
        account: Account,
        id: Long,
    ): ResultActionsDsl = mockMvc.post("/appointments/$id/close") { header(AUTHORIZATION, account.bearer) }

    private fun result(
        account: Account,
        id: Long,
    ): ResultActionsDsl = mockMvc.get("/appointments/$id/result") { header(AUTHORIZATION, account.bearer) }

    private fun json(actions: ResultActionsDsl): JsonNode = objectMapper.readTree(actions.andReturn().response.contentAsString)

    private fun notifiedUserIds(
        appointmentId: Long,
        type: String,
    ): List<Long> =
        jdbcTemplate
            .queryForList(
                "SELECT user_id FROM notifications WHERE appointment_id = ? AND type = ?",
                Long::class.java,
                appointmentId,
                type,
            ).filterNotNull()

    /** 고정 날짜를 쓰면 그날이 지난 뒤 지난 약속이 되니까 늘 사흘 뒤로 잡아요 */
    private fun startsAt(): String =
        OffsetDateTime
            .now(KST)
            .plusDays(3)
            .truncatedTo(ChronoUnit.MINUTES)
            .toString()

    companion object {
        private const val AUTHORIZATION = "Authorization"
        private const val TITLE = "토요일 성수 브런치"
        private val KST = ZoneOffset.ofHours(9)
    }
}
