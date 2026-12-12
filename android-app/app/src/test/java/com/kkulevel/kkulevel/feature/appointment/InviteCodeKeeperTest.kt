package com.kkulevel.kkulevel.feature.appointment

import com.kkulevel.kkulevel.core.session.SessionStore
import com.kkulevel.kkulevel.core.session.SessionUser
import com.kkulevel.kkulevel.core.session.SignInResult
import com.kkulevel.kkulevel.core.session.TokenPersistence
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class InviteCodeKeeperTest {
    private val sessions = SessionStore(MemoryToken())

    @Test
    fun `세션이 끝나면서 지운 뒤에 코드를 보관한다`() = runTest {
        sessions.install(SignInResult("token", SessionUser(id = 1, nickname = "나", onboarded = true)))
        val keeper = SessionInviteCodeKeeper(sessions, backgroundScope)

        keeper.keepAfterSignOut("ABC123")
        runCurrent()
        assertNull(sessions.pendingInvite.value)

        sessions.expire(sessions.snapshot()!!)
        runCurrent()

        assertEquals("ABC123", sessions.pendingInvite.value)
    }

    @Test
    fun `먼저 보관하면 세션이 끝날 때 지워져서 기다려야 한다`() = runTest {
        sessions.install(SignInResult("token", SessionUser(id = 1, nickname = "나", onboarded = true)))
        val keeper = SessionInviteCodeKeeper(sessions, backgroundScope)

        keeper.keep("ABC123")
        sessions.expire(sessions.snapshot()!!)

        assertNull(sessions.pendingInvite.value)
    }

    @Test
    fun `세션이 끝나지 않으면 보관하지 않는다`() = runTest {
        sessions.install(SignInResult("token", SessionUser(id = 1, nickname = "나", onboarded = true)))
        val keeper = SessionInviteCodeKeeper(sessions, backgroundScope)

        keeper.keepAfterSignOut("ABC123")
        advanceTimeBy(5_001)
        sessions.expire(sessions.snapshot()!!)
        runCurrent()

        assertNull(sessions.pendingInvite.value)
    }

    @Test
    fun `이미 로그아웃 상태면 바로 보관한다`() = runTest {
        val keeper = SessionInviteCodeKeeper(sessions, backgroundScope)

        keeper.keepAfterSignOut("K7Q2MX")
        runCurrent()

        assertEquals("K7Q2MX", sessions.pendingInvite.value)
    }

    private class MemoryToken : TokenPersistence {
        private var saved: String? = null

        override suspend fun read() = saved

        override suspend fun save(token: String) {
            saved = token
        }

        override suspend fun clear() {
            saved = null
        }
    }
}
