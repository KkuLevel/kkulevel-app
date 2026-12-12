package com.kkulevel.friend.service

import com.kkulevel.friend.domain.FriendLookupRepository
import com.kkulevel.support.IntegrationTest
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.transaction.PlatformTransactionManager

@IntegrationTest
class FriendCodeServiceTest(
    @Autowired private val lookupRepository: FriendLookupRepository,
    @Autowired private val transactionManager: PlatformTransactionManager,
    @Autowired private val jdbcTemplate: JdbcTemplate,
) {
    @AfterEach
    fun cleanUp() {
        jdbcTemplate.update("UPDATE users SET friend_code = NULL WHERE id IN (?, ?)", TAKEN_BY, ME)
    }

    @Test
    fun `만든 코드가 다른 사람과 겹치면 새 코드로 다시 만든다`() {
        jdbcTemplate.update("UPDATE users SET friend_code = 'TAKEN234' WHERE id = ?", TAKEN_BY)
        val codes = ArrayDeque(listOf("TAKEN234", "FRESH567"))
        val service = FriendCodeService(lookupRepository, transactionManager) { codes.removeFirst() }

        assertThat(service.getOrAssign(ME)).isEqualTo("FRESH567")
        assertThat(codes).isEmpty()
    }

    @Test
    fun `이미 코드가 있으면 새로 만들지 않는다`() {
        val service = FriendCodeService(lookupRepository, transactionManager) { "ONCE2345" }
        assertThat(service.getOrAssign(ME)).isEqualTo("ONCE2345")

        val again = FriendCodeService(lookupRepository, transactionManager) { error("must not generate") }
        assertThat(again.getOrAssign(ME)).isEqualTo("ONCE2345")
    }

    @Test
    fun `사용자 행이 없으면 다시 만들지 않고 바로 실패한다`() {
        var generated = 0
        val service = FriendCodeService(lookupRepository, transactionManager) { "GONE${++generated}234" }

        assertThatThrownBy { service.getOrAssign(999_999) }.isInstanceOf(IllegalStateException::class.java)
        assertThat(generated).isEqualTo(1)
    }

    @Test
    fun `계속 겹치면 마지막 충돌을 원인으로 실패한다`() {
        jdbcTemplate.update("UPDATE users SET friend_code = 'TAKEN234' WHERE id = ?", TAKEN_BY)
        val service = FriendCodeService(lookupRepository, transactionManager) { "TAKEN234" }

        assertThatThrownBy { service.getOrAssign(ME) }
            .isInstanceOf(IllegalStateException::class.java)
            .hasCauseInstanceOf(DataIntegrityViolationException::class.java)
    }

    private companion object {
        const val TAKEN_BY = 88L
        const val ME = 89L
    }
}
