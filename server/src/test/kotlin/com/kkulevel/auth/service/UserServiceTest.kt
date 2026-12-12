package com.kkulevel.auth.service

import com.kkulevel.auth.domain.UserRepository
import com.kkulevel.auth.dto.ActiveUser
import com.kkulevel.auth.dto.UpdateMeRequest
import com.kkulevel.common.auth.SessionTokenService
import com.kkulevel.scale.service.ScaleService
import com.kkulevel.support.IntegrationTest
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.context.ApplicationEventPublisher
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import java.util.UUID

@IntegrationTest
class UserServiceTest(
    @Autowired private val userService: UserService,
    @Autowired private val userRepository: UserRepository,
    @Autowired private val sessionTokenService: SessionTokenService,
    @Autowired private val scaleService: ScaleService,
    @Autowired private val eventPublisher: ApplicationEventPublisher,
    @Autowired private val transactionManager: PlatformTransactionManager,
    @Autowired private val jdbcTemplate: JdbcTemplate,
) {
    @AfterEach
    fun cleanUp() {
        jdbcTemplate.update(
            "UPDATE users SET friend_code = NULL WHERE friend_code IN ('FIND2345', 'GONE2345', 'ONCE2345', 'TAKEN234', 'FRESH567', 'STUCK234', 'KEEP2345')",
        )
    }

    private fun serviceWithCodes(newCode: () -> String) =
        UserService(userRepository, sessionTokenService, scaleService, eventPublisher, transactionManager, newCode)

    private fun setFriendCode(
        userId: Long,
        code: String,
    ) {
        jdbcTemplate.update("UPDATE users SET friend_code = ? WHERE id = ?", code, userId)
    }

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

    @Test
    fun `탈퇴하지 않은 사용자만 id와 닉네임으로 돌려주고 없는 id와 중복 id는 무시한다`() {
        val alice = newUser("앨리스")
        val noNickname = newUser(nickname = null)
        val withdrawn = newUser("떠난사람", withdrawn = true)

        val result = userService.findActiveUsers(listOf(alice, noNickname, withdrawn, alice, 999_999_999L))

        assertThat(result).containsExactlyInAnyOrder(ActiveUser(alice, "앨리스"), ActiveUser(noNickname, null))
        assertThat(userService.findActiveUsers(emptyList())).isEmpty()
    }

    @Test
    fun `탈퇴한 사용자의 id만 돌려주고 활동 중인 id와 없는 id는 뺀다`() {
        val alice = newUser("앨리스")
        val withdrawn = newUser("떠난사람", withdrawn = true)

        assertThat(userService.findWithdrawnUserIds(listOf(alice, withdrawn, withdrawn, 999_999_999L))).containsExactly(withdrawn)
        assertThat(userService.findWithdrawnUserIds(emptyList())).isEmpty()
    }

    @Test
    fun `친구 코드로 탈퇴하지 않은 사용자를 찾고 공백과 대소문자는 무시한다`() {
        val alice = newUser("앨리스")
        val withdrawn = newUser("떠난사람", withdrawn = true)
        setFriendCode(alice, "FIND2345")
        setFriendCode(withdrawn, "GONE2345")

        assertThat(userService.findActiveByFriendCode("  find2345 ")).isEqualTo(ActiveUser(alice, "앨리스"))
        assertThat(userService.findActiveByFriendCode("GONE2345")).isNull()
        assertThat(userService.findActiveByFriendCode("NONE2345")).isNull()
    }

    @Test
    fun `친구 코드가 없으면 8자리로 만들어 채우고 그 뒤로는 같은 코드를 돌려준다`() {
        val me = newUser("나")

        val code = userService.getOrAssignFriendCode(me)

        assertThat(code).matches("[A-Z2-9]{8}")
        assertThat(userService.getOrAssignFriendCode(me)).isEqualTo(code)
        assertThat(userService.findActiveByFriendCode(code)?.id).isEqualTo(me)
    }

    @Test
    fun `이미 코드가 있으면 새로 만들지 않는다`() {
        val me = newUser("나")
        assertThat(serviceWithCodes { "ONCE2345" }.getOrAssignFriendCode(me)).isEqualTo("ONCE2345")

        assertThat(serviceWithCodes { error("must not generate") }.getOrAssignFriendCode(me)).isEqualTo("ONCE2345")
    }

    @Test
    fun `만든 코드가 다른 사람과 겹치면 새 코드로 다시 만든다`() {
        setFriendCode(newUser("먼저"), "TAKEN234")
        val me = newUser("나")
        val codes = ArrayDeque(listOf("TAKEN234", "FRESH567"))

        assertThat(serviceWithCodes { codes.removeFirst() }.getOrAssignFriendCode(me)).isEqualTo("FRESH567")
        assertThat(codes).isEmpty()
    }

    @Test
    fun `사용자 행이 없으면 다시 만들지 않고 바로 실패한다`() {
        var generated = 0

        assertThatThrownBy { serviceWithCodes { "GONE${++generated}234" }.getOrAssignFriendCode(999_999_999L) }
            .isInstanceOf(IllegalStateException::class.java)
        assertThat(generated).isEqualTo(1)
    }

    @Test
    fun `계속 겹치면 마지막 충돌을 원인으로 실패한다`() {
        setFriendCode(newUser("먼저"), "STUCK234")
        val me = newUser("나")

        assertThatThrownBy { serviceWithCodes { "STUCK234" }.getOrAssignFriendCode(me) }
            .isInstanceOf(IllegalStateException::class.java)
            .hasCauseInstanceOf(DataIntegrityViolationException::class.java)
    }

    @Test
    fun `호출한 쪽 트랜잭션 안에서 불러도 친구 코드가 채워진다`() {
        val me = newUser("나")

        val code = TransactionTemplate(transactionManager).execute { userService.getOrAssignFriendCode(me) }

        assertThat(code).matches("[A-Z2-9]{8}")
        assertThat(jdbcTemplate.queryForObject("SELECT friend_code FROM users WHERE id = ?", String::class.java, me)).isEqualTo(code)
    }

    @Test
    fun `읽기 전용 트랜잭션 안에서 불러도 친구 코드가 채워진다`() {
        val me = newUser("나")

        val code = TransactionTemplate(transactionManager).apply { isReadOnly = true }.execute { userService.getOrAssignFriendCode(me) }

        assertThat(jdbcTemplate.queryForObject("SELECT friend_code FROM users WHERE id = ?", String::class.java, me)).isEqualTo(code)
    }

    @Test
    fun `친구 코드를 채운 뒤 닉네임을 바꾸거나 탈퇴해도 코드가 남는다`() {
        val me = newUser("나")
        assertThat(serviceWithCodes { "KEEP2345" }.getOrAssignFriendCode(me)).isEqualTo("KEEP2345")

        userService.update(me, UpdateMeRequest(nickname = "바뀐이름"))
        assertThat(jdbcTemplate.queryForObject("SELECT friend_code FROM users WHERE id = ?", String::class.java, me)).isEqualTo("KEEP2345")

        userService.withdraw(me)
        assertThat(jdbcTemplate.queryForObject("SELECT friend_code FROM users WHERE id = ?", String::class.java, me)).isEqualTo("KEEP2345")
    }
}
