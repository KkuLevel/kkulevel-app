package com.kkulevel.auth.service

import com.kkulevel.support.IntegrationTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import java.util.UUID

@IntegrationTest
class UserServiceTest(
    @Autowired private val userService: UserService,
    @Autowired private val jdbcTemplate: JdbcTemplate,
) {
    private fun newUser(
        nickname: String?,
        withdrawn: Boolean = false,
    ): Long =
        checkNotNull(
            jdbcTemplate.queryForObject(
                """
                INSERT INTO users (login_type, provider_sub, nickname, created_at, deleted_at)
                VALUES ('kakao', ?, ?, now(), CASE WHEN ? THEN now() END)
                RETURNING id
                """.trimIndent(),
                Long::class.java,
                if (withdrawn) null else "sub-${UUID.randomUUID()}",
                nickname,
                withdrawn,
            ),
        )

    @Test
    fun `참여자 닉네임을 id로 찾을 수 있게 한 번에 돌려준다`() {
        val alice = newUser("앨리스")
        val bob = newUser("밥")

        assertThat(userService.findNicknames(listOf(alice, bob))).isEqualTo(mapOf(alice to "앨리스", bob to "밥"))
    }

    @Test
    fun `닉네임이 없는 사용자와 없는 id는 빠지고 탈퇴한 사용자는 들어간다`() {
        val named = newUser("꾸밈초보")
        val noNickname = newUser(nickname = null)
        val withdrawn = newUser("떠난사람", withdrawn = true)

        val result = userService.findNicknames(listOf(named, noNickname, withdrawn, named, 999_999_999L))

        assertThat(result).isEqualTo(mapOf(named to "꾸밈초보", withdrawn to "떠난사람"))
    }

    @Test
    fun `빈 입력이면 빈 Map이다`() {
        assertThat(userService.findNicknames(emptyList())).isEmpty()
    }
}
