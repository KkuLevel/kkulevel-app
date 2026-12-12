package com.kkulevel.onboarding.controller

import com.kkulevel.support.IntegrationTest
import com.kkulevel.support.TestIdTokens
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.put
import tools.jackson.databind.ObjectMapper

@IntegrationTest
class OnboardingControllerTest(
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val objectMapper: ObjectMapper,
    @Autowired private val jdbcTemplate: JdbcTemplate,
) {
    /** 카카오로 새로 가입한 사용자의 (user_id, Bearer 헤더) */
    private fun newUser(): Pair<Long, String> {
        val body =
            mockMvc
                .post("/auth/oauth/kakao") {
                    contentType = MediaType.APPLICATION_JSON
                    content = objectMapper.writeValueAsString(mapOf("id_token" to TestIdTokens.kakao()))
                }.andReturn()
                .response.contentAsString
        val json = objectMapper.readTree(body)
        return json["user"]["id"].asLong() to "Bearer ${json["access_token"].asString()}"
    }

    /** 착장 id → 기준 레벨 (테스트에서만 DB로 직접 읽어요) */
    private fun outfitLevels(): Map<Long, Int> =
        jdbcTemplate
            .queryForList("SELECT id, level FROM reference_outfits ORDER BY display_order")
            .associate { (it["id"] as Number).toLong() to (it["level"] as Int) }

    private fun submit(
        bearer: String,
        scores: Map<Long, Int>,
    ): ResultActionsDsl =
        mockMvc.put("/onboarding/ratings") {
            header("Authorization", bearer)
            contentType = MediaType.APPLICATION_JSON
            content =
                objectMapper.writeValueAsString(
                    mapOf("ratings" to scores.map { (id, score) -> mapOf("outfit_id" to id, "score" to score) }),
                )
        }

    private fun storedScores(userId: Long): Map<Long, Int> =
        jdbcTemplate
            .queryForList("SELECT outfit_id, score FROM onboarding_ratings WHERE user_id = ?", userId)
            .associate { (it["outfit_id"] as Number).toLong() to (it["score"] as Int) }

    /** 레벨 → 이미지 경로 (`GET /onboarding/level-outfits`) */
    private fun levelOutfits(bearer: String): Map<Int, String> {
        val body =
            mockMvc
                .get("/onboarding/level-outfits") { header("Authorization", bearer) }
                .andExpect { status { isOk() } }
                .andReturn()
                .response.contentAsString
        return objectMapper
            .readTree(body)["items"]
            .toList()
            .associate { it["level"].asInt() to it["image_url"].asString() }
    }

    /** 그 점수를 준 착장 중 보여 주는 순서가 가장 앞인 것의 이미지 경로 */
    private fun firstImageWithScore(
        scores: Map<Long, Int>,
        score: Int,
    ): String = "/onboarding/outfits/${outfitLevels().keys.first { scores[it] == score }}/image"

    @Test
    fun `기준 착장 15장을 보여 주는 순서대로 주고 기준 레벨은 넣지 않는다`() {
        val (_, bearer) = newUser()

        val body =
            mockMvc
                .get("/onboarding/outfits") { header("Authorization", bearer) }
                .andExpect {
                    status { isOk() }
                    jsonPath("$.items.length()") { value(15) }
                    jsonPath("$.items[0].display_order") { value(1) }
                    jsonPath("$.items[0].image_url") { value(org.hamcrest.Matchers.startsWith("/onboarding/outfits/")) }
                    jsonPath("$.items[0].level") { doesNotExist() }
                    jsonPath("$.level_labels.length()") { value(5) }
                    jsonPath("$.level_labels[0].label") { value("집 앞 편의점") }
                }.andReturn()
                .response.contentAsString

        // 착장 항목 어디에도 기준 레벨이 없어야 해요 (level_labels의 level은 구간 번호라 괜찮아요)
        val items = objectMapper.readTree(body)["items"]
        assertThat(items.all { !it.has("level") && !it.has("ref_level") }).isTrue()
    }

    @Test
    fun `착장 이미지를 받는다`() {
        val (_, bearer) = newUser()
        val id = outfitLevels().keys.first()

        mockMvc.get("/onboarding/outfits/$id/image") { header("Authorization", bearer) }.andExpect {
            status { isOk() }
            content { contentType("image/webp") }
        }
    }

    @Test
    fun `토큰이 없으면 착장 목록과 이미지를 볼 수 없다`() {
        mockMvc.get("/onboarding/outfits").andExpect { status { isUnauthorized() } }
        mockMvc.get("/onboarding/outfits/${outfitLevels().keys.first()}/image").andExpect { status { isUnauthorized() } }
        mockMvc.get("/onboarding/level-outfits").andExpect { status { isUnauthorized() } }
    }

    @Test
    fun `레벨마다 내가 그 점수를 준 착장 중 먼저 보여 주는 것을 주고 기준 레벨은 넣지 않는다`() {
        val (_, bearer) = newUser()
        // 기준 레벨과 같은 점수를 주면 점수마다 착장이 3장씩 있어요
        val scores = outfitLevels()
        submit(bearer, scores).andExpect { status { isOk() } }

        val body =
            mockMvc
                .get("/onboarding/level-outfits") { header("Authorization", bearer) }
                .andExpect {
                    status { isOk() }
                    jsonPath("$.items.length()") { value(5) }
                }.andReturn()
                .response.contentAsString

        val items = objectMapper.readTree(body)["items"].toList()
        assertThat(items.map { it.propertyNames().toSet() }).allMatch { it == setOf("level", "image_url") }
        assertThat(levelOutfits(bearer)).isEqualTo((1..5).associateWith { firstImageWithScore(scores, it) })
    }

    @Test
    fun `그 점수를 준 착장이 없으면 점수가 가장 가까운 착장이고 같으면 낮은 점수 쪽이며 다시 매기면 바뀐다`() {
        val (_, bearer) = newUser()
        val levels = outfitLevels()
        submit(bearer, levels).andExpect { status { isOk() } }

        // 다시 매겨서 1·3·5점을 준 착장이 없게 해요: 기준 1·2 → 2점, 기준 3·4·5 → 4점
        val scores = levels.mapValues { (_, level) -> if (level <= 2) 2 else 4 }
        submit(bearer, scores).andExpect { status { isOk() } }

        val twoPoints = firstImageWithScore(scores, 2)
        val fourPoints = firstImageWithScore(scores, 4)
        assertThat(levelOutfits(bearer)).isEqualTo(
            // Lv 3은 2점과 4점이 똑같이 가까워서 낮은 2점 쪽이에요
            mapOf(1 to twoPoints, 2 to twoPoints, 3 to twoPoints, 4 to fourPoints, 5 to fourPoints),
        )
    }

    @Test
    fun `평가하지 않았으면 레벨별 착장은 빈 목록이다`() {
        val (_, bearer) = newUser()

        mockMvc.get("/onboarding/level-outfits") { header("Authorization", bearer) }.andExpect {
            status { isOk() }
            jsonPath("$.items.length()") { value(0) }
        }
    }

    @Test
    fun `모든 착장을 평가하면 저장하고 스케일을 학습한다`() {
        val (userId, bearer) = newUser()
        val levels = outfitLevels()
        // 기준보다 1점씩 낮게 (1은 그대로)
        val scores = levels.mapValues { (_, level) -> maxOf(1, level - 1) }

        submit(bearer, scores).andExpect {
            status { isOk() }
            jsonPath("$.mean_offset") { value(org.hamcrest.Matchers.lessThan(0.0)) }
        }

        assertThat(storedScores(userId)).isEqualTo(scores)
        mockMvc.get("/users/me") { header("Authorization", bearer) }.andExpect { jsonPath("$.onboarded") { value(true) } }
    }

    @Test
    fun `다시 평가하면 예전 점수를 덮어쓴다`() {
        val (userId, bearer) = newUser()
        val levels = outfitLevels()
        submit(bearer, levels).andExpect { status { isOk() } }

        val again = levels.mapValues { (_, level) -> minOf(5, level + 1) }
        submit(bearer, again).andExpect { status { isOk() } }

        assertThat(storedScores(userId)).isEqualTo(again)
    }

    @Test
    fun `점수가 전부 같으면 422이고 예전 점수는 그대로다`() {
        val (userId, bearer) = newUser()
        val levels = outfitLevels()
        submit(bearer, levels).andExpect { status { isOk() } }

        submit(bearer, levels.mapValues { 3 }).andExpect {
            status { isUnprocessableContent() }
            jsonPath("$.error.code") { value("SCALE_NOT_FITTABLE") }
        }

        assertThat(storedScores(userId)).isEqualTo(levels)
    }

    @Test
    fun `빠지거나 중복이거나 없는 착장, 범위 밖 점수는 400`() {
        val (_, bearer) = newUser()
        val levels = outfitLevels()
        val firstId = levels.keys.first()

        // 하나 빠짐
        submit(bearer, levels - firstId).andExpect {
            status { isBadRequest() }
            jsonPath("$.error.message") { value("all ${levels.size} reference outfits must be rated") }
        }
        // 없는 착장. 15장을 다 매겼어도 없는 id가 섞이면 그 id를 알려 줘요
        submit(bearer, levels + (999_999L to 3)).andExpect {
            status { isBadRequest() }
            jsonPath("$.error.message") { value("outfit [999999] not found") }
        }
        // 없는 착장으로 하나를 바꿔 개수가 맞아도 400
        submit(bearer, levels - firstId + (999_999L to 3)).andExpect {
            status { isBadRequest() }
            jsonPath("$.error.message") { value("outfit [999999] not found") }
        }
        // 점수 범위 밖
        submit(bearer, levels + (firstId to 6)).andExpect { status { isBadRequest() } }
        // 중복
        mockMvc
            .put("/onboarding/ratings") {
                header("Authorization", bearer)
                contentType = MediaType.APPLICATION_JSON
                content =
                    objectMapper.writeValueAsString(
                        mapOf(
                            "ratings" to
                                (
                                    levels.map { (id, level) -> mapOf("outfit_id" to id, "score" to level) } +
                                        mapOf("outfit_id" to firstId, "score" to 2)
                                ),
                        ),
                    )
            }.andExpect { status { isBadRequest() } }
    }
}
