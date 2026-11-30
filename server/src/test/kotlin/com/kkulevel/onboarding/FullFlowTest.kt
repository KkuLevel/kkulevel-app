package com.kkulevel.onboarding

import com.kkulevel.support.IntegrationTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.put
import tools.jackson.databind.ObjectMapper
import java.util.UUID

/**
 * handoff 완료 기준 "새 계정으로 가입 → 온보딩 → 홈"을 실제 PostgreSQL(Testcontainers)로 한 번에 확인해요.
 * 앱이 부르는 순서 그대로 API를 불러요.
 */
@IntegrationTest
class FullFlowTest(
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val objectMapper: ObjectMapper,
    @Autowired private val jdbcTemplate: JdbcTemplate,
) {
    @Test
    fun `가입하고 기준 착장을 평가하면 스케일이 생기고 로그아웃하면 토큰이 막힌다`() {
        // 01-B 이메일 가입 → 바로 로그인된 세션 토큰
        val signup =
            mockMvc
                .post("/auth/signup") {
                    contentType = MediaType.APPLICATION_JSON
                    content =
                        objectMapper.writeValueAsString(
                            mapOf(
                                "email" to "flow-${UUID.randomUUID()}@example.com",
                                "password" to "abcd1234",
                                "nickname" to "꾸밈초보",
                                "terms_agreed" to true,
                            ),
                        )
                }.andExpect { status { isCreated() } }
                .andReturn()
                .response.contentAsString
        val body = objectMapper.readTree(signup)
        val userId = body["user"]["id"].asLong()
        val bearer = "Bearer ${body["access_token"].asString()}"

        // 02-0 → 02: 기준 착장 목록
        val outfits =
            mockMvc
                .get("/onboarding/outfits") { header("Authorization", bearer) }
                .andExpect { status { isOk() } }
                .andReturn()
                .response.contentAsString
        val outfitIds = mutableListOf<Long>()
        objectMapper.readTree(outfits)["items"].forEach { item -> outfitIds.add(item["id"].asLong()) }
        assertThat(outfitIds).hasSize(15)

        // 02 → 02-9: 기준과 비슷하게 매기되 높은 레벨은 1점 낮게 (실제 사용자처럼 기준과 상관있게)
        val levels =
            jdbcTemplate
                .queryForList("SELECT id, level FROM reference_outfits")
                .associate { (it["id"] as Number).toLong() to (it["level"] as Int) }
        mockMvc
            .put("/onboarding/ratings") {
                header("Authorization", bearer)
                contentType = MediaType.APPLICATION_JSON
                content =
                    objectMapper.writeValueAsString(
                        mapOf(
                            "ratings" to
                                outfitIds.map { id ->
                                    mapOf<String, Any>("outfit_id" to id, "score" to maxOf(1, levels.getValue(id) - 1))
                                },
                        ),
                    )
            }.andExpect {
                status { isOk() }
                jsonPath("$.mean_offset") { exists() }
            }

        // 03 홈 진입 조건: onboarded
        mockMvc.get("/users/me") { header("Authorization", bearer) }.andExpect {
            jsonPath("$.onboarded") { value(true) }
            jsonPath("$.nickname") { value("꾸밈초보") }
        }
        assertThat(count("onboarding_ratings", userId)).isEqualTo(15)
        assertThat(count("user_scales", userId)).isEqualTo(1)

        // 로그아웃하면 같은 토큰으로는 아무 API도 못 불러요
        mockMvc.post("/auth/logout") { header("Authorization", bearer) }.andExpect { status { isNoContent() } }
        mockMvc.get("/onboarding/outfits") { header("Authorization", bearer) }.andExpect { status { isUnauthorized() } }
    }

    private fun count(
        table: String,
        userId: Long,
    ): Int = jdbcTemplate.queryForObject("SELECT count(*) FROM $table WHERE user_id = ?", Int::class.java, userId)!!
}
