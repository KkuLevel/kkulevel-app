package com.kkulevel.onboarding

import com.kkulevel.support.IntegrationTest
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.core.io.ClassPathResource
import org.springframework.jdbc.core.JdbcTemplate
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 빈 DB에 마이그레이션을 적용하면 #37에서 정한 기준 착장과 구간 설명 문구가 들어 있는지 확인해요. */
@IntegrationTest
class ReferenceSeedTest(
    @Autowired private val jdbcTemplate: JdbcTemplate,
) {
    @Test
    fun `기준 착장이 레벨 1~5마다 3장씩 들어 있다`() {
        val counts =
            jdbcTemplate
                .queryForList("SELECT level, count(*) AS n FROM reference_outfits GROUP BY level ORDER BY level")
                .associate { (it["level"] as Int) to (it["n"] as Long) }

        assertEquals((1..5).associateWith { 3L }, counts)
    }

    @Test
    fun `보여 주는 순서에서 이웃한 착장의 레벨이 같지 않다`() {
        val levels = jdbcTemplate.queryForList("SELECT level FROM reference_outfits ORDER BY display_order", Int::class.java)

        levels.zipWithNext().forEach { (prev, next) -> assertTrue(prev != next, "adjacent outfits share level $prev") }
    }

    @Test
    fun `기준 착장의 image_path가 가리키는 파일이 클래스패스에 있다`() {
        val paths = jdbcTemplate.queryForList("SELECT image_path FROM reference_outfits", String::class.java).filterNotNull()

        assertEquals(15, paths.size)
        paths.forEach { assertTrue(ClassPathResource(it).exists(), "$it is missing") }
    }

    @Test
    fun `구간 설명 문구가 레벨 1~5마다 정한 문구로 들어 있다`() {
        val labels =
            jdbcTemplate
                .queryForList("SELECT level, label FROM level_labels ORDER BY level")
                .associate { (it["level"] as Int) to (it["label"] as String) }

        assertEquals(
            mapOf(1 to "집 앞 편의점", 2 to "동네 카페", 3 to "친구랑 저녁 약속", 4 to "데이트·소개팅", 5 to "꾸꾸꾸꾸꾸"),
            labels,
        )
    }
}
