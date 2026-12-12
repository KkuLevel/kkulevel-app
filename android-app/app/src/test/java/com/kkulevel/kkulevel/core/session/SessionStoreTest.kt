package com.kkulevel.kkulevel.core.session

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class SessionStoreTest {
    private val persistence = FakeTokenPersistence()
    private val store = SessionStore(persistence)

    @Test
    fun aLate401DoesNotExpireTheNewSession() = runBlocking {
        store.install(signedIn("first"))
        val old = checkNotNull(store.snapshot())
        store.install(signedIn("second"))
        store.expire(old)
        assertEquals("second", store.snapshot()?.token)
        assertEquals("second", persistence.saved)
    }

    @Test
    fun logoutFailureStillClearsLocalSession() = runBlocking {
        store.install(signedIn("first"))
        val error = runCatching { store.end { throw IOException("network") } }.exceptionOrNull()
        assertTrue(error is IOException)
        assertNull(store.snapshot())
        assertNull(persistence.saved)
    }

    @Test
    fun newLoginIsPersistedAfterLogoutAndOnlyOneLogoutRuns() = runBlocking {
        store.install(signedIn("first"))
        val logoutStarted = CompletableDeferred<Unit>()
        val finishLogout = CompletableDeferred<Unit>()
        val logout = async {
            store.end {
                assertEquals("first", it.token)
                logoutStarted.complete(Unit)
                finishLogout.await()
            }
        }
        logoutStarted.await()
        var duplicateCalled = false
        val duplicate = async { store.end { duplicateCalled = true } }
        yield()
        val login = async { store.install(signedIn("second")) }
        yield()
        assertFalse(login.isCompleted)
        finishLogout.complete(Unit)
        logout.await()
        duplicate.await()
        login.await()
        assertFalse(duplicateCalled)
        assertEquals("second", persistence.saved)
    }

    @Test
    fun accountDataIsClearedAfterTheNewSessionIsActive() = runBlocking {
        var tokenWhenCleared: String? = null
        lateinit var switching: SessionStore
        switching = SessionStore(persistence) { tokenWhenCleared = switching.snapshot()?.token }
        switching.install(signedIn("first"))
        tokenWhenCleared = null

        switching.install(signedIn("second", userId = 2))

        assertEquals("second", tokenWhenCleared)
    }

    private fun signedIn(token: String, userId: Long = 1) =
        SignInResult(token, SessionUser(id = userId, nickname = "검증", onboarded = true))

    private class FakeTokenPersistence : TokenPersistence {
        var saved: String? = null
        override suspend fun read() = saved
        override suspend fun save(token: String) { saved = token }
        override suspend fun clear() { saved = null }
    }
}
