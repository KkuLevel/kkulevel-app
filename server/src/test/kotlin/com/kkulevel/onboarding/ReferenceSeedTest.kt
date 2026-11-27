package com.kkulevel.onboarding

import com.kkulevel.support.IntegrationTest
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.core.io.ClassPathResource
import org.springframework.jdbc.core.JdbcTemplate
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 빈 DB에 마이그레이션을 적용하면 기준 착장과 구간 설명 문구가 들어 있는지 확인해요. */
@IntegrationTest
class ReferenceSeedTest(
    @Autowired private val jdbcTemplate: JdbcTemplate,
) {
    @Test
    fun `기준 착장이 레벨 1~5마다 들어 있다`() {
        val levels = jdbcTemplate.queryForList("SELECT level FROM reference_outfits ORDER BY level", Int::class.java)

        assertEquals(listOf(1, 2, 3, 4, 5), levels)
    }

    @Test
    fun `기준 착장의 image_path가 가리키는 파일이 클래스패스에 있다`() {
        val paths = jdbcTemplate.queryForList("SELECT image_path FROM reference_outfits", String::class.java)

        paths.forEach { assertTrue(ClassPathResource(it!!).exists(), "$it is missing") }
    }

    @Test
    fun `구간 설명 문구가 레벨 1~5마다 있고 1과 5는 확정 문구다`() {
        val labels =
            jdbcTemplate
                .queryForList("SELECT level, label FROM level_labels ORDER BY level")
                .associate { (it["level"] as Int) to (it["label"] as String) }

        assertEquals(setOf(1, 2, 3, 4, 5), labels.keys)
        assertEquals("집 앞 편의점", labels[1])
        assertEquals("꾸꾸꾸꾸꾸", labels[5])
    }
}
